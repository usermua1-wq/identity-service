import { Alert, Checkbox, Col, DatePicker, Form, Input, InputNumber, Modal, Row, Space, Table, Tag, Typography } from 'antd';
import { Select } from '../../components/Select';
import type { ColumnsType } from 'antd/es/table';
import type { Dayjs } from 'dayjs';
import { useEffect, useState } from 'react';
import { classesApi, enrollmentsApi, studentsApi } from '../../api/endpoints';
import { errorMessage } from '../../api/errors';
import type { ClassInfo, DiscountReason, Page, Student } from '../../api/types';
import { DISCOUNT_REASON, options } from '../labels';

interface Values {
  trial: boolean;
  joinedAt?: Dayjs;
  discountPercent?: number;
  discountReason?: DiscountReason;
}

const PAGE_SIZE = 10;

/**
 * AD-08 from a class: tick several students in a table and enroll them together.
 * Each is enrolled on its own call, so BR-03 (full class, time clash) is checked by the server per student;
 * those that fail are listed with the server's reason and stay ticked, the rest are enrolled.
 */
export function ClassEnrollModal({
  open,
  clazz,
  onClose,
  onDone,
}: {
  open: boolean;
  clazz: ClassInfo;
  onClose: () => void;
  onDone: () => void;
}) {
  const [form] = Form.useForm<Values>();
  const [q, setQ] = useState<string>();
  const [page, setPage] = useState(0);
  // Students whose level is in the class level's school stage (THCS/THPT); a level without one: that level only.
  const levelFilter = clazz.level.grade ? { levelGrade: clazz.level.grade } : { levelId: clazz.level.id };
  const levelText = clazz.level.grade ? `${clazz.level.name} (${clazz.level.grade})` : clazz.level.name;
  const [students, setStudents] = useState<Page<Student>>();
  const [loading, setLoading] = useState(false);
  // Students currently in the class (any status but LEFT): they can't be ticked.
  const [inClass, setInClass] = useState<Set<string>>(new Set());
  const [selected, setSelected] = useState<Student[]>([]);
  const [error, setError] = useState<string>();
  const [failures, setFailures] = useState<{ student: Student; message: string }[]>([]);
  const [enrolledCount, setEnrolledCount] = useState(0);
  const [saving, setSaving] = useState(false);

  const loadInClass = async () => {
    const current = await classesApi.students(clazz.id);
    setInClass(new Set(current.map((e) => e.studentId)));
  };

  useEffect(() => {
    if (!open) return;
    form.resetFields();
    form.setFieldsValue({ trial: false });
    setQ(undefined);
    setPage(0);
    setSelected([]);
    setError(undefined);
    setFailures([]);
    setEnrolledCount(0);
    loadInClass().catch((e) => setError(errorMessage(e)));
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [open, clazz.id]);

  useEffect(() => {
    if (!open) return;
    setLoading(true);
    studentsApi
      .list({ q, status: 'ACTIVE', ...levelFilter, page, size: PAGE_SIZE })
      .then(setStudents)
      .catch((e) => setError(errorMessage(e)))
      .finally(() => setLoading(false));
    // eslint-disable-next-line react-hooks/exhaustive-deps -- levelFilter comes from these two
  }, [open, q, page, clazz.level.id, clazz.level.grade]);

  const freeSeats = Math.max(0, clazz.maxStudents - clazz.enrolledCount - enrolledCount);

  const submit = async () => {
    const values = await form.validateFields();
    if (selected.length === 0) {
      setError('Chọn ít nhất một học sinh.');
      return;
    }
    setSaving(true);
    setError(undefined);
    const failed: { student: Student; message: string }[] = [];
    let enrolled = 0;
    for (const student of selected) {
      try {
        await enrollmentsApi.enroll({
          studentId: student.id,
          classId: clazz.id,
          trial: values.trial,
          joinedAt: values.joinedAt?.format('YYYY-MM-DD'),
          discountPercent: values.discountPercent ?? 0,
          discountReason: values.discountReason,
        });
        enrolled++;
      } catch (e) {
        failed.push({ student, message: errorMessage(e) });
      }
    }
    setSaving(false);
    setEnrolledCount((n) => n + enrolled);
    if (failed.length === 0) {
      onDone();
      return;
    }
    setFailures(failed);
    setSelected(failed.map((f) => f.student));
    await loadInClass().catch(() => undefined);
  };

  const columns: ColumnsType<Student> = [
    { title: 'Mã', dataIndex: 'code', width: 90 },
    {
      title: 'Họ tên',
      key: 'name',
      render: (_, s) => (
        <Space size={4} wrap>
          {s.fullName}
          {inClass.has(s.id) && <Tag>Đã trong lớp</Tag>}
        </Space>
      ),
    },
    { title: 'Cấp độ', key: 'level', responsive: ['md'], render: (_, s) => s.level?.name ?? '—' },
    {
      title: 'Trường · lớp',
      key: 'school',
      responsive: ['md'],
      render: (_, s) => [s.school, s.schoolGrade].filter(Boolean).join(' · ') || '—',
    },
    {
      title: 'Phụ huynh',
      key: 'parent',
      responsive: ['md'],
      render: (_, s) => (
        <div>
          {s.parentName && <div>{s.parentName}</div>}
          {s.parentPhone && <Typography.Text type="secondary">{s.parentPhone}</Typography.Text>}
        </div>
      ),
    },
  ];

  return (
    <Modal
      open={open}
      width={960}
      title={`Ghi danh vào lớp ${clazz.name}`}
      okText={selected.length > 0 ? `Ghi danh ${selected.length} học sinh` : 'Ghi danh'}
      cancelText={enrolledCount > 0 ? 'Đóng' : 'Hủy'}
      confirmLoading={saving}
      onOk={submit}
      // After a partly failed attempt some students are already in: the page must reload then.
      onCancel={enrolledCount > 0 ? onDone : onClose}
      forceRender
    >
      {error && <Alert type="error" title={error} showIcon style={{ marginBottom: 16 }} />}
      {failures.length > 0 && (
        <Alert
          type="warning"
          showIcon
          style={{ marginBottom: 16 }}
          title={`Đã ghi danh ${enrolledCount} học sinh. ${failures.length} học sinh chưa ghi danh được (vẫn đang được chọn):`}
          description={
            <ul style={{ margin: 0, paddingLeft: 20 }}>
              {failures.map((f) => (
                <li key={f.student.id}>
                  <b>
                    {f.student.code} · {f.student.fullName}
                  </b>
                  : {f.message}
                </li>
              ))}
            </ul>
          }
        />
      )}
      <Form form={form} name="class-enroll" layout="vertical">
        {/* Every field has a label and no help text under it, so labels and inputs line up across the row. */}
        <Row gutter={16} align="top">
          <Col xs={24} md={6}>
            <Form.Item name="joinedAt" label="Ngày vào lớp">
              <DatePicker format="DD/MM/YYYY" placeholder="Bỏ trống: hôm nay" style={{ width: '100%' }} />
            </Form.Item>
          </Col>
          <Col xs={12} md={5}>
            <Form.Item name="discountPercent" label="Giảm học phí (%)">
              <InputNumber min={0} max={100} style={{ width: '100%' }} placeholder="0" />
            </Form.Item>
          </Col>
          <Col xs={12} md={7}>
            <Form.Item name="discountReason" label="Lý do giảm">
              <Select allowClear options={options(DISCOUNT_REASON)} />
            </Form.Item>
          </Col>
          <Col xs={24} md={6}>
            <Form.Item name="trial" label="Hình thức" valuePropName="checked">
              {/* Same height as the inputs beside it, so the checkbox sits on their line. */}
              <Checkbox style={{ height: 32, alignItems: 'center' }}>Học thử</Checkbox>
            </Form.Item>
          </Col>
        </Row>
      </Form>
      <Typography.Text type="secondary" style={{ display: 'block', marginTop: -8, marginBottom: 12 }}>
        Ngày vào lớp, giảm phí và học thử áp dụng cho mọi học sinh được chọn.
      </Typography.Text>
      <Space style={{ width: '100%', justifyContent: 'space-between', marginBottom: 12 }} wrap>
        <Space wrap>
          <Input.Search
            enterButton="Tìm kiếm"
            allowClear
            placeholder="Tìm theo tên, mã HS, SĐT phụ huynh"
            style={{ width: 400, maxWidth: '100%' }}
            onSearch={(value) => {
              setQ(value || undefined);
              setPage(0);
            }}
          />
          <Typography.Text>
            Cấp độ lớp: <Tag color={clazz.level.grade === 'THPT' ? 'purple' : 'blue'}>{levelText}</Tag>
            <Typography.Text type="secondary">
              {clazz.level.grade ? `hiện học sinh có cấp độ thuộc ${clazz.level.grade}` : 'hiện học sinh cùng cấp độ'}
            </Typography.Text>
          </Typography.Text>
        </Space>
        <Space size={12} wrap>
          <Typography.Text>
            Đã chọn <b>{selected.length}</b>
          </Typography.Text>
          <Typography.Text type={selected.length > freeSeats ? 'danger' : 'secondary'}>
            Còn {freeSeats} chỗ
          </Typography.Text>
        </Space>
      </Space>
      <Table
        rowKey="id"
        size="small"
        loading={loading}
        columns={columns}
        dataSource={students?.items}
        scroll={{ x: true }}
        locale={{
          emptyText: clazz.level.grade
            ? `Không có học sinh nào có cấp độ thuộc ${clazz.level.grade}. Đặt cấp độ cho học sinh ở màn Học sinh.`
            : `Không có học sinh nào ở cấp độ ${clazz.level.name}. Đặt cấp độ cho học sinh ở màn Học sinh.`,
        }}
        rowSelection={{
          preserveSelectedRowKeys: true,
          selectedRowKeys: selected.map((s) => s.id),
          getCheckboxProps: (s) => ({ disabled: inClass.has(s.id) }),
          onChange: (keys, rows) =>
            // Go by the keys: a row ticked on another page may not come back in rows, but is remembered in prev.
            setSelected((prev) => {
              const byId = new Map([...prev, ...rows.filter(Boolean)].map((s) => [s.id, s]));
              return keys.map((k) => byId.get(String(k))).filter((s): s is Student => !!s);
            }),
        }}
        pagination={{
          current: (students?.page ?? 0) + 1,
          pageSize: PAGE_SIZE,
          total: students?.totalElements ?? 0,
          showSizeChanger: false,
          onChange: (p) => setPage(p - 1),
        }}
      />
    </Modal>
  );
}
