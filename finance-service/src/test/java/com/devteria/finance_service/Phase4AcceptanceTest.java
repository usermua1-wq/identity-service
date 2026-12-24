package com.devteria.finance_service;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Acceptance criteria of docs/spec/phase-4-hoc-phi.md. Fees are paid ahead: the January invoice charges January's
 * scheduled sessions, and the February invoice settles what really happened in January. The numbers are the same as
 * when this test ran inside the identity service.
 * <p>
 * January 2027: "Toán 9A" (Mon-Wed-Fri, 1.200.000 đ a month) has 13 sessions; "Lý 9B" (Tue-Thu, 150.000 đ a
 * session) has 8.
 */
@DisplayName("Phase 4 acceptance criteria")
class Phase4AcceptanceTest extends FinanceTestBase {
    String mathClass;
    String physicsClass;

    @BeforeEach
    void setUp() throws Exception {
        mathClass = IDENTITY.clazz("Toán 9A", 2, 4, 6);
        physicsClass = IDENTITY.clazz("Lý 9B", 3, 5);
        feePlan(mathClass, "MONTHLY", 1_200_000, "2026-12-01");
        feePlan(physicsClass, "PER_SESSION", 150_000, "2026-12-01");
    }

    @Nested
    @DisplayName("1. A student in 2 classes gets exactly 1 invoice a month, with 2 lines")
    class OneInvoicePerMonth {
        @Test
        void twoClassesOneInvoiceTwoLines() throws Exception {
            String an = studentInBoth("Nguyễn An");

            assertThat(generate("2027-01").at("/created").asInt()).isEqualTo(1);
            JsonNode invoice = onlyInvoice(an, "2027-01");
            assertThat(invoice.at("/invoice/status").asText()).isEqualTo("DRAFT");
            assertThat(invoice.at("/invoice/studentName").asText()).isEqualTo("Nguyễn An");
            assertThat(invoice.at("/lines")).hasSize(2);
            JsonNode mathLine = line(invoice, "Toán 9A");
            assertThat(mathLine.at("/billableSessions").asInt()).isEqualTo(13);
            assertThat(mathLine.at("/plannedSessions").asInt()).isEqualTo(13);
            assertThat(mathLine.at("/amount").asLong()).isEqualTo(1_200_000);
            JsonNode physicsLine = line(invoice, "Lý 9B");
            assertThat(physicsLine.at("/billableSessions").asInt()).isEqualTo(8);
            assertThat(physicsLine.at("/amount").asLong()).isEqualTo(1_200_000);
            assertThat(invoice.at("/invoice/amountDue").asLong()).isEqualTo(2_400_000);

            // Running it again updates the same draft instead of making a second invoice.
            assertThat(generate("2027-01").at("/updated").asInt()).isEqualTo(1);
            assertThat(invoicesOf(an)).hasSize(1);

            // Issued: the family is told, and it isn't remade.
            clock.set("2027-01-01", "08:00");
            send(post("/admin/invoices/" + invoice.at("/invoice/id").asText() + "/issue"), ADMIN, null)
                    .andExpect(jsonPath("$.result.status").value("ISSUED"))
                    .andExpect(jsonPath("$.result.dueDate").value("2027-01-11"));
            assertThat(generate("2027-01").at("/skipped").asInt()).isEqualTo(1);
            outboxSender.deliver();
            assertThat(IDENTITY.notices("INVOICE_ISSUED")).singleElement().satisfies(n -> {
                assertThat(n.studentId()).isEqualTo(an);
                assertThat(n.invoiceId()).isEqualTo(invoice.at("/invoice/id").asText());
            });
        }
    }

    @Nested
    @DisplayName("2. A session the center cancels without a makeup isn't charged; a session the student misses is")
    class CancelledSessions {
        @Test
        void cancelledBeforeBillingIsLeftOut() throws Exception {
            String an = studentInBoth("Nguyễn An");
            IDENTITY.cancel(mathClass, "2027-01-06");
            IDENTITY.cancel(physicsClass, "2027-01-07");

            generate("2027-01");
            JsonNode invoice = onlyInvoice(an, "2027-01");
            assertThat(line(invoice, "Toán 9A").at("/billableSessions").asInt()).isEqualTo(12);
            assertThat(line(invoice, "Toán 9A").at("/amount").asLong()).isEqualTo(1_108_000); // 1.200.000 × 12/13
            assertThat(line(invoice, "Lý 9B").at("/billableSessions").asInt()).isEqualTo(7);
            assertThat(line(invoice, "Lý 9B").at("/amount").asLong()).isEqualTo(1_050_000);
        }

        /** That a missed session stays charged is decided by what identity sends: BillingApiTest there. */
        @Test
        void changesAfterIssuingAreSettledNextMonth() throws Exception {
            String an = studentInBoth("Nguyễn An");
            generate("2027-01");
            clock.set("2027-01-01", "08:00");
            issueAll("2027-01");

            // One Toán session cancelled and not made up, another cancelled but made up for the whole class.
            IDENTITY.cancel(mathClass, "2027-01-20");
            IDENTITY.cancel(mathClass, "2027-01-22");
            IDENTITY.makeupForAll(mathClass, "2027-01-23");

            clock.set("2027-02-01", "08:00");
            generate("2027-02");
            JsonNode february = onlyInvoice(an, "2027-02");
            List<JsonNode> adjustments = lines(february, "ADJUSTMENT");
            // Only Toán changed: 12 of 13 sessions were held → 1.108.000 instead of 1.200.000.
            assertThat(adjustments).hasSize(1);
            assertThat(adjustments.get(0).at("/className").asText()).isEqualTo("Toán 9A");
            assertThat(adjustments.get(0).at("/period").asText()).isEqualTo("2027-01");
            assertThat(adjustments.get(0).at("/billableSessions").asInt()).isEqualTo(-1);
            assertThat(adjustments.get(0).at("/amount").asLong()).isEqualTo(-92_000);
            // February itself: Toán 12 sessions (full month), Lý 8 sessions.
            assertThat(lines(february, "CHARGE")).hasSize(2);
            assertThat(february.at("/invoice/total").asLong()).isEqualTo(1_200_000 + 1_200_000 - 92_000);
            // The unpaid January invoice is carried in as previous debt.
            assertThat(february.at("/invoice/previousDebt").asLong()).isEqualTo(2_400_000);
        }
    }

    @Nested
    @DisplayName("3. Joining mid-month (monthly fee) is prorated by the sessions left; a trial isn't charged")
    class Proration {
        @Test
        void midMonthJoinAndTrial() throws Exception {
            String binh = IDENTITY.student("Trần Bình");
            IDENTITY.enroll(binh, mathClass, LocalDate.parse("2027-01-13"), 0);
            String chi = IDENTITY.student("Lê Chi");
            String trial = IDENTITY.trial(chi, mathClass);

            assertThat(generate("2027-01").at("/created").asInt()).isEqualTo(1);
            // From 13/01: 13, 15, 18, 20, 22, 25, 27, 29 → 8 of 13 → 1.200.000 × 8/13 = 738.461,5 → 738.000
            JsonNode binhLine = line(onlyInvoice(binh, "2027-01"), "Toán 9A");
            assertThat(binhLine.at("/billableSessions").asInt()).isEqualTo(8);
            assertThat(binhLine.at("/amount").asLong()).isEqualTo(738_000);
            assertThat(invoicesOf(chi)).isEmpty();

            // Chi joins for real on 15/01: February charges February and settles 15–31/01 (7 sessions).
            clock.set("2027-01-01", "08:00");
            issueAll("2027-01");
            IDENTITY.activate(trial, LocalDate.parse("2027-01-15"));
            clock.set("2027-02-01", "08:00");
            generate("2027-02");
            JsonNode february = onlyInvoice(chi, "2027-02");
            assertThat(lines(february, "CHARGE").get(0).at("/amount").asLong()).isEqualTo(1_200_000);
            JsonNode settle = lines(february, "ADJUSTMENT").get(0);
            assertThat(settle.at("/billableSessions").asInt()).isEqualTo(7);
            assertThat(settle.at("/amount").asLong()).isEqualTo(646_000); // 1.200.000 × 7/13 = 646.153,8
        }

        @Test
        void holdAndLeaveStopFees() throws Exception {
            String an = IDENTITY.student("Nguyễn An");
            String mathEnrollment = IDENTITY.enroll(an, mathClass);
            String physicsEnrollment = IDENTITY.enroll(an, physicsClass);
            generate("2027-01");
            clock.set("2027-01-01", "08:00");
            issueAll("2027-01");

            // BR-12: Toán on hold from 16/01, Lý left on 15/01.
            IDENTITY.hold(mathEnrollment, LocalDate.parse("2027-01-16"));
            IDENTITY.leave(physicsEnrollment, LocalDate.parse("2027-01-15"));

            clock.set("2027-02-01", "08:00");
            generate("2027-02");
            JsonNode february = onlyInvoice(an, "2027-02");
            assertThat(lines(february, "CHARGE")).isEmpty();
            Map<String, Long> settled = new HashMap<>();
            lines(february, "ADJUSTMENT").forEach(l -> settled.put(l.at("/className").asText(), l.at("/amount").asLong()));
            // Toán: 7 of 13 before the hold (1, 4, 6, 8, 11, 13, 15) → 646.000 instead of 1.200.000.
            // Lý: 4 of 8 before leaving (5, 7, 12, 14) → 600.000 instead of 1.200.000.
            assertThat(settled).containsEntry("Toán 9A", 646_000L - 1_200_000L).containsEntry("Lý 9B", -600_000L);
        }

        @Test
        @DisplayName("Who left before a month whose previous month was never billed gets no invoice")
        void leftBeforeTheFirstRun() throws Exception {
            String an = IDENTITY.student("Nguyễn An");
            IDENTITY.leave(IDENTITY.enroll(an, mathClass), LocalDate.parse("2026-12-20"));
            assertThat(generate("2027-01").at("/created").asInt()).isZero();
            assertThat(invoicesOf(an)).isEmpty();
        }
    }

    @Nested
    @DisplayName("4. A partial payment makes the invoice PARTIAL; the rest becomes next month's debt")
    class PartialPayments {
        @Test
        void partialThenCarriedToNextMonth() throws Exception {
            String an = studentInBoth("Nguyễn An");
            generate("2027-01");
            String january = onlyInvoice(an, "2027-01").at("/invoice/id").asText();
            clock.set("2027-01-01", "08:00");
            issueAll("2027-01");

            clock.set("2027-01-05", "10:00");
            JsonNode receipt = result(send(post("/admin/invoices/" + january + "/payments"), ADMIN,
                    Map.of("amount", 1_000_000, "method", "CASH", "note", "Mẹ An đóng")));
            assertThat(receipt.at("/code").asText()).isEqualTo("BL00001");
            assertThat(receipt.at("/receivedByName").asText()).isEqualTo(ADMIN);
            send(get("/admin/payments/" + receipt.at("/id").asText()), ADMIN, null)
                    .andExpect(jsonPath("$.result.receivedByName").value(ADMIN))
                    .andExpect(jsonPath("$.result.studentName").value("Nguyễn An"))
                    .andExpect(jsonPath("$.result.amount").value(1_000_000));
            send(get("/admin/invoices/" + january), ADMIN, null)
                    .andExpect(jsonPath("$.result.invoice.status").value("PARTIAL"))
                    .andExpect(jsonPath("$.result.invoice.remaining").value(1_400_000));
            // Never more than what is left.
            send(post("/admin/invoices/" + january + "/payments"), ADMIN, Map.of("amount", 1_400_001, "method", "TRANSFER"))
                    .andExpect(jsonPath("$.code").value(1072));

            // Past the due date: OVERDUE and one reminder.
            clock.set("2027-01-12", "07:30");
            assertThat(overdueTask.run()).isEqualTo(1);
            assertThat(overdueTask.run()).isZero();
            send(get("/admin/invoices/" + january), ADMIN, null)
                    .andExpect(jsonPath("$.result.invoice.status").value("OVERDUE"));
            outboxSender.deliver();
            assertThat(IDENTITY.notices("PAYMENT_REMINDER")).hasSize(1);

            // February: the 1.400.000 left moves in, and January is locked.
            clock.set("2027-02-01", "08:00");
            generate("2027-02");
            String february = onlyInvoice(an, "2027-02").at("/invoice/id").asText();
            JsonNode issued = result(send(post("/admin/invoices/" + february + "/issue"), ADMIN, null));
            assertThat(issued.at("/previousDebt").asLong()).isEqualTo(1_400_000);
            assertThat(issued.at("/amountDue").asLong()).isEqualTo(1_200_000 + 1_200_000 + 1_400_000);
            send(get("/admin/invoices/" + january), ADMIN, null)
                    .andExpect(jsonPath("$.result.invoice.locked").value(true));
            pay(january, 100_000).andExpect(jsonPath("$.code").value(1071));

            // Debts count the newest invoice only, so nothing is counted twice.
            JsonNode debts = result(send(get("/admin/debts"), ADMIN, null));
            assertThat(debts.at("/count").asInt()).isEqualTo(1);
            assertThat(debts.at("/total").asLong()).isEqualTo(3_800_000);
            assertThat(result(send(get("/admin/debts?classId=" + physicsClass), ADMIN, null)).at("/count").asInt())
                    .isEqualTo(1);
            assertThat(internal("/internal/debts").at("/total").asLong()).isEqualTo(3_800_000);
            assertThat(internal("/internal/students-owing")).extracting(JsonNode::asText).containsExactly(an);

            // Paying it all off.
            pay(february, 3_800_000).andExpect(status().isOk());
            send(get("/admin/invoices/" + february), ADMIN, null)
                    .andExpect(jsonPath("$.result.invoice.status").value("PAID"));
            assertThat(result(send(get("/admin/debts"), ADMIN, null)).at("/count").asInt()).isZero();
            assertThat(internal("/internal/students-owing")).isEmpty();
            JsonNode revenue = internal("/internal/revenue?month=2027-02");
            assertThat(revenue.at("/collected").asLong()).isEqualTo(3_800_000);
            assertThat(revenue.at("/billed").asLong()).isEqualTo(2_400_000);
            assertThat(revenue.at("/outstanding").asLong()).isZero();
            assertThat(revenue.at("/classes").findValuesAsText("className")).containsExactlyInAnyOrder("Toán 9A", "Lý 9B");
        }

        @Test
        @DisplayName("Families are told once that the due date is near, as many days ahead as the setting says")
        void dueSoon() throws Exception {
            studentInBoth("Nguyễn An");
            generate("2027-01");
            clock.set("2027-01-01", "08:00");
            issueAll("2027-01"); // due 11/01
            clock.set("2027-01-07", "07:30");
            assertThat(overdueTask.remindDueSoon()).isZero(); // 4 days ahead: not yet
            clock.set("2027-01-08", "07:30");
            assertThat(overdueTask.remindDueSoon()).isEqualTo(1);
            assertThat(overdueTask.remindDueSoon()).isZero();
            outboxSender.deliver();
            assertThat(IDENTITY.notices("PAYMENT_DUE_SOON")).singleElement()
                    .satisfies(n -> assertThat(n.title()).isEqualTo("Sắp đến hạn học phí: Nguyễn An"));
        }

        @Test
        @DisplayName("The due date follows the setting at the moment of issuing")
        void dueDaysSetting() throws Exception {
            String an = studentInBoth("Nguyễn An");
            generate("2027-01");
            IDENTITY.settings = new com.devteria.finance_service.identity.IdentityData.Settings(1, 5, 3);
            clock.set("2027-01-01", "08:00");
            issueAll("2027-01");
            assertThat(onlyInvoice(an, "2027-01").at("/invoice/dueDate").asText()).isEqualTo("2027-01-06");
        }
    }

    @Nested
    @DisplayName("5. An invoice with payments can't be deleted; adjustments leave a trail")
    class NoDeleting {
        @Test
        void voidRefusedAdjustmentAudited() throws Exception {
            String an = IDENTITY.student("Nguyễn An");
            IDENTITY.enroll(an, mathClass);
            generate("2027-01");
            String invoice = onlyInvoice(an, "2027-01").at("/invoice/id").asText();
            clock.set("2027-01-01", "08:00");
            issueAll("2027-01");
            pay(invoice, 500_000).andExpect(status().isOk());

            // There is no delete; voiding a paid invoice is refused.
            send(delete("/admin/invoices/" + invoice), ADMIN, null).andExpect(status().isMethodNotAllowed());
            send(post("/admin/invoices/" + invoice + "/void"), ADMIN, Map.of("reason", "Lập nhầm"))
                    .andExpect(jsonPath("$.code").value(1070));

            // An adjustment needs a reason and is in the audit log.
            send(post("/admin/invoices/" + invoice + "/lines"), ADMIN,
                    Map.of("description", "Giảm học bổng", "amount", -200_000)).andExpect(jsonPath("$.code").value(1020));
            JsonNode adjusted = result(send(post("/admin/invoices/" + invoice + "/lines"), ADMIN,
                    Map.of("description", "Giảm học bổng", "amount", -200_000, "reason", "Học sinh giỏi kỳ I")));
            assertThat(adjusted.at("/invoice/amountDue").asLong()).isEqualTo(1_000_000);
            assertThat(adjusted.at("/invoice/remaining").asLong()).isEqualTo(500_000);
            assertThat(lines(adjusted, "MANUAL").get(0).at("/reason").asText()).isEqualTo("Học sinh giỏi kỳ I");
            outboxSender.deliver();
            assertThat(IDENTITY.audits()).anySatisfy(a -> {
                assertThat(a.tableName()).isEqualTo("invoices");
                assertThat(a.recordId()).isEqualTo(invoice);
                assertThat(a.userId()).isEqualTo("id-admin");
                assertThat(a.ip()).isEqualTo("127.0.0.1");
                assertThat(a.newValue()).contains("Học sinh giỏi kỳ I");
                assertThat(a.oldValue()).contains("\"amountDue\":1200000");
            });
            assertThat(IDENTITY.audits()).anyMatch(a -> a.tableName().equals("payments") && a.action().equals("CREATE"));

            // An invoice without payments can be voided, with its reason kept.
            String bao = IDENTITY.student("Phạm Bảo");
            IDENTITY.enroll(bao, mathClass);
            generate("2027-01");
            String draft = onlyInvoice(bao, "2027-01").at("/invoice/id").asText();
            send(post("/admin/invoices/" + draft + "/void"), ADMIN, Map.of("reason", "Học sinh chuyển trung tâm"))
                    .andExpect(jsonPath("$.result.status").value("VOID"))
                    .andExpect(jsonPath("$.result.voidReason").value("Học sinh chuyển trung tâm"));
        }
    }

    @Nested
    @DisplayName("6. A teacher calling fee APIs gets 403; a family sees only its own children's invoices")
    class Access {
        @Test
        void teacherForbiddenFamilyScoped() throws Exception {
            String an = IDENTITY.student("Nguyễn An");
            String binh = IDENTITY.student("Trần Bình");
            IDENTITY.enroll(an, mathClass);
            IDENTITY.enroll(binh, mathClass);
            String anFamily = IDENTITY.family("0912000001", an);
            String binhFamily = IDENTITY.family("0912000002", binh);
            IDENTITY.account("teacher", "TEACHER", "GV Hoa", false);
            generate("2027-01");
            String anInvoice = onlyInvoice(an, "2027-01").at("/invoice/id").asText();

            for (String user : List.of("teacher", anFamily)) {
                for (String path : List.of("/admin/invoices", "/admin/invoices/" + anInvoice, "/admin/debts",
                        "/admin/classes/" + mathClass + "/fee-plans")) {
                    send(get(path), user, null).andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value(1006));
                }
                send(post("/admin/invoices/" + anInvoice + "/payments"), user, Map.of("amount", 1000, "method", "CASH"))
                        .andExpect(status().isForbidden());
            }
            for (String user : List.of("teacher", ADMIN)) {
                send(get("/family/students/" + an + "/invoices"), user, null).andExpect(status().isForbidden());
                send(get("/family/invoices/" + anInvoice), user, null).andExpect(status().isForbidden());
            }

            // Drafts are not shown to families.
            assertThat(result(send(get("/family/students/" + an + "/invoices"), anFamily, null))).isEmpty();
            send(get("/family/invoices/" + anInvoice), anFamily, null).andExpect(status().isForbidden());

            clock.set("2027-01-01", "08:00");
            issueAll("2027-01");
            pay(anInvoice, 200_000).andExpect(status().isOk());
            JsonNode mine = result(send(get("/family/students/" + an + "/invoices"), anFamily, null));
            assertThat(mine).hasSize(1);
            JsonNode detail = result(send(get("/family/invoices/" + anInvoice), anFamily, null));
            assertThat(detail.at("/lines/0/billableSessions").asInt()).isEqualTo(13);
            assertThat(detail.at("/transfer/bankAccount").asText()).isEqualTo("0123456789");
            assertThat(detail.at("/transfer/note").asText()).isEqualTo("HP " + mine.at("/0/code").asText() + " HS00001");
            JsonNode payments = result(send(get("/family/students/" + an + "/payments"), anFamily, null));
            assertThat(payments).hasSize(1);
            assertThat(payments.at("/0/receivedByName").asText("")).isIn("", "null"); // staff names stay inside

            for (String path : List.of("/family/students/" + an + "/invoices", "/family/invoices/" + anInvoice,
                    "/family/students/" + an + "/payments", "/family/invoices/does-not-exist")) {
                send(get(path), binhFamily, null).andExpect(status().isForbidden());
            }
        }

        @Test
        void tokensAndKey() throws Exception {
            send(get("/admin/invoices"), null, null).andExpect(jsonPath("$.code").value(1007));
            send(get("/admin/invoices"), "nobody", null).andExpect(status().isUnauthorized());
            send(get("/admin/invoices"), "locked", null).andExpect(jsonPath("$.code").value(1010));
            IDENTITY.account("newadmin", "ADMIN", null, true);
            send(get("/admin/invoices"), "newadmin", null).andExpect(jsonPath("$.code").value(1012));

            // No user token opens /internal, and the key opens nothing else.
            for (String path : List.of("/internal/debts", "/internal/revenue?month=2027-01", "/internal/students-owing")) {
                send(get(path), ADMIN, null).andExpect(status().isUnauthorized());
                mockMvc.perform(get(path).header("X-Service-Key", "wrong")).andExpect(status().isUnauthorized());
            }
            mockMvc.perform(get("/admin/debts").header("X-Service-Key", FakeIdentity.KEY)).andExpect(status().isUnauthorized());
            send(get("/nothing/here"), ADMIN, null).andExpect(status().isForbidden());
        }
    }

    @Nested
    @DisplayName("7. The formula (discount, proration, previous debt) in whole đồng (see also FeeCalculatorTest)")
    class Formula {
        @Test
        void discountProrationAndDebtOnOneInvoice() throws Exception {
            String an = IDENTITY.student("Nguyễn An");
            IDENTITY.enroll(an, mathClass, FakeIdentity.START, 10);
            IDENTITY.enroll(an, physicsClass, LocalDate.parse("2027-01-19"), 15);

            generate("2027-01");
            JsonNode invoice = onlyInvoice(an, "2027-01");
            // Toán: 1.200.000, 10% → 120.000. Lý from 19/01: 19, 21, 26, 28 → 600.000, 15% → 90.000.
            assertThat(line(invoice, "Toán 9A").at("/discount").asLong()).isEqualTo(120_000);
            assertThat(line(invoice, "Lý 9B").at("/amount").asLong()).isEqualTo(600_000);
            assertThat(line(invoice, "Lý 9B").at("/discount").asLong()).isEqualTo(90_000);
            assertThat(invoice.at("/invoice/total").asLong()).isEqualTo(1_800_000);
            assertThat(invoice.at("/invoice/discount").asLong()).isEqualTo(210_000);
            assertThat(invoice.at("/invoice/amountDue").asLong()).isEqualTo(1_590_000);
            // Every amount is a whole number of thousands.
            assertThat(invoice.at("/lines")).allMatch(l -> l.at("/amount").asLong() % 1000 == 0
                    && l.at("/discount").asLong() % 1000 == 0);

            clock.set("2027-01-01", "08:00");
            issueAll("2027-01");
            String january = invoice.at("/invoice/id").asText();
            pay(january, 1_590_000).andExpect(status().isOk());
            // An overpayment credit (a refund line) carries into February as negative debt.
            send(post("/admin/invoices/" + january + "/lines"), ADMIN,
                    Map.of("description", "Hoàn tiền buổi nghỉ lễ", "amount", -50_000, "reason", "Trung tâm nghỉ 1 buổi"))
                    .andExpect(jsonPath("$.result.invoice.remaining").value(-50_000))
                    .andExpect(jsonPath("$.result.invoice.status").value("PAID"));
            clock.set("2027-02-01", "08:00");
            generate("2027-02");
            JsonNode february = onlyInvoice(an, "2027-02");
            assertThat(february.at("/invoice/previousDebt").asLong()).isEqualTo(-50_000);
            // February: Toán 1.200.000 − 120.000; Lý 8 × 150.000 = 1.200.000 − 180.000; − 50.000 credit.
            assertThat(february.at("/invoice/amountDue").asLong()).isEqualTo(1_080_000 + 1_020_000 - 50_000);
        }
    }

    @Nested
    @DisplayName("Fee plans and the invoice search")
    class PlansAndSearch {
        @Test
        void plans() throws Exception {
            String path = "/admin/classes/" + mathClass + "/fee-plans";
            Map<String, Object> next = Map.of("type", "MONTHLY", "unitPrice", 1_300_000, "effectiveFrom", "2027-03-01");
            JsonNode plan = result(send(post(path), ADMIN, next));
            send(post(path), ADMIN, next).andExpect(jsonPath("$.code").value(1066));
            send(post("/admin/classes/nope/fee-plans"), ADMIN, next).andExpect(jsonPath("$.code").value(1026));
            JsonNode all = result(send(get(path), ADMIN, null));
            assertThat(all).hasSize(2);
            send(delete(path + "/" + all.at("/1/id").asText()), ADMIN, null).andExpect(jsonPath("$.code").value(1067));
            send(delete(path + "/" + plan.at("/id").asText()), ADMIN, null).andExpect(status().isOk());
            assertThat(result(send(get(path), ADMIN, null))).hasSize(1);
        }

        @Test
        void searchByNameCodeClassAndStatus() throws Exception {
            studentInBoth("Nguyễn Đức An");
            IDENTITY.enroll(IDENTITY.student("Trần Bình"), mathClass);
            generate("2027-01");
            assertThat(search("q", "đức")).containsExactly("Nguyễn Đức An");
            assertThat(search("q", "duc an")).containsExactly("Nguyễn Đức An"); // as MySQL did: accents don't matter
            assertThat(search("q", "hs00002")).containsExactly("Trần Bình");
            assertThat(search("q", "pt0000")).hasSize(2);
            assertThat(search("q", "không có")).isEmpty();
            assertThat(search("classId", physicsClass)).containsExactly("Nguyễn Đức An");
            assertThat(search("status", "ISSUED")).isEmpty();
            assertThat(search("period", "2027-01")).hasSize(2);
        }

        private List<String> search(String name, String value) throws Exception {
            return result(send(get("/admin/invoices").param(name, value), ADMIN, null)).at("/items").findValuesAsText("studentName");
        }
    }

    private String studentInBoth(String name) {
        String id = IDENTITY.student(name);
        IDENTITY.enroll(id, mathClass);
        IDENTITY.enroll(id, physicsClass);
        return id;
    }
}
