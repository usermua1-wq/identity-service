import {
  App,
  AutoComplete,
  Button,
  Card,
  Col,
  Collapse,
  DatePicker,
  Descriptions,
  Input,
  InputNumber,
  Row,
  Spin,
  Table,
  Tag,
  Tooltip,
  Typography,
} from 'antd';
import type { ColumnsType } from 'antd/es/table';
import dayjs, { type Dayjs } from 'dayjs';
import { useCallback, useEffect, useMemo, useState } from 'react';
import { errorMessage } from '../../api/errors';
import {
  apiPrefixes,
  queryLogApi,
  type LoggedQuery,
  type QueryFacets,
  type QueryLogDetail,
  type QueryLogFilter,
  type QueryLogSummary,
  type StatementType,
} from '../../api/queryLogs';
import type { Page } from '../../api/types';
import { Select } from '../../components/Select';

const PAGE_SIZE = 50;
/** Tables shown on a row; the rest are in a tooltip. */
const MAX_TABLES = 4;

const TYPE_COLORS: Record<StatementType, string> = {
  SELECT: 'blue',
  INSERT: 'green',
  UPDATE: 'orange',
  DELETE: 'red',
  OTHER: 'default',
};

const METHODS = ['GET', 'POST', 'PUT', 'PATCH', 'DELETE'];

/** Filters typed into text boxes: applied with the search button or Enter, not on every key. */
type Draft = Pick<QueryLogFilter, 'api' | 'path' | 'username' | 'requestId' | 'text' | 'minDurationMs'>;

/** The pretty SQL with its --[param] notes in another colour. */
function SqlBlock({ sql }: { sql: string }) {
  return (
    <pre className="sql-block">
      {sql.split('\n').map((line, i) => {
        const at = line.lastIndexOf('  --[');
        return (
          <div key={i}>
            {at < 0 ? (
              line
            ) : (
              <>
                {line.slice(0, at)}
                <span className="sql-param-note">{line.slice(at)}</span>
              </>
            )}
          </div>
        );
      })}
    </pre>
  );
}

/** One statement of an action: pretty SQL with its values, the SQL as sent, and the parameters. */
function QueryBody({ query, copy }: { query: LoggedQuery; copy: (text: string) => void }) {
  const [showRaw, setShowRaw] = useState(false);
  return (
    <div>
      {query.error && <Typography.Paragraph type="danger">Lỗi: {query.error}</Typography.Paragraph>}
      <div style={{ display: 'flex', gap: 8, marginBottom: 4 }}>
        <Button size="small" onClick={() => copy(query.prettySql)}>
          Chép SQL
        </Button>
        <Button size="small" onClick={() => setShowRaw((v) => !v)}>
          {showRaw ? 'Ẩn SQL Hibernate' : 'Xem SQL Hibernate gửi đi (có dấu ?)'}
        </Button>
      </div>
      <SqlBlock sql={query.prettySql} />
      {showRaw && <pre className="sql-block">{query.rawSql}</pre>}
      {query.params.length > 0 && (
        <Table
          size="small"
          rowKey="index"
          pagination={false}
          dataSource={query.params}
          style={{ maxWidth: 900 }}
          columns={[
            { title: '#', dataIndex: 'index', width: 50 },
            { title: 'Tham số', dataIndex: 'name', render: (v: string) => <Typography.Text code>{v}</Typography.Text> },
            { title: 'Kiểu', dataIndex: 'type', width: 110 },
            {
              title: 'Giá trị',
              dataIndex: 'value',
              render: (v?: string | null) => (v == null ? <Tag>NULL</Tag> : <Typography.Text>{v}</Typography.Text>),
            },
          ]}
        />
      )}
    </div>
  );
}

/** One action in full, loaded when its row is opened: its statements in order, each opened on click. */
function ActionDetail({ id }: { id: number }) {
  const { message } = App.useApp();
  const [detail, setDetail] = useState<QueryLogDetail>();

  useEffect(() => {
    queryLogApi.get(id).then(setDetail).catch((e) => message.error(errorMessage(e)));
  }, [id, message]);

  if (!detail) return <Spin />;
  const copy = async (text: string) => {
    try {
      await navigator.clipboard.writeText(text);
      message.success('Đã chép SQL');
    } catch {
      message.error('Không chép được, hãy bôi đen và chép tay.');
    }
  };
  const { summary, queries } = detail;
  const omitted = summary.queryCount - queries.length;
  return (
    <div>
      <Descriptions size="small" column={{ xs: 1, md: 2 }} style={{ marginBottom: 8 }}>
        <Descriptions.Item label="Đường dẫn">{`${summary.httpMethod ?? ''} ${summary.path ?? ''}`}</Descriptions.Item>
        <Descriptions.Item label="Mẫu đường dẫn">{summary.pathPattern ?? '—'}</Descriptions.Item>
        <Descriptions.Item label="Request ID">{summary.requestId ?? '—'}</Descriptions.Item>
        <Descriptions.Item label="Thời gian SQL">{summary.durationMs} ms</Descriptions.Item>
      </Descriptions>
      <Button
        size="small"
        style={{ marginBottom: 8 }}
        onClick={() => copy(queries.map((q) => `${q.prettySql};`).join('\n\n'))}
      >
        Chép tất cả {queries.length} câu
      </Button>
      <Collapse
        size="small"
        defaultActiveKey={queries.length === 1 ? ['1'] : []}
        items={queries.map((q) => ({
          key: String(q.index),
          label: (
            <span>
              {q.index}. <Tag color={TYPE_COLORS[q.statementType]}>{q.statementType}</Tag>
              {q.tables.join(', ')}
              {!q.success && (
                <Tag color="error" style={{ marginLeft: 8 }}>
                  Lỗi
                </Tag>
              )}
            </span>
          ),
          extra: <Typography.Text type="secondary">{q.durationMs} ms</Typography.Text>,
          children: <QueryBody query={q} copy={copy} />,
        }))}
      />
      {omitted > 0 && (
        <Typography.Text type="secondary">Còn {omitted} câu nữa không được lưu vì thao tác chạy quá nhiều câu.</Typography.Text>
      )}
    </div>
  );
}

/** Query log: one row per user action (API call) with the SQL it ran, searchable by module, API and SQL details. */
export function QueryLogsPage() {
  const { message } = App.useApp();
  const [facets, setFacets] = useState<QueryFacets>();
  const [filter, setFilter] = useState<QueryLogFilter>({ page: 0, size: PAGE_SIZE });
  const [draft, setDraft] = useState<Draft>({});
  const [range, setRange] = useState<[Dayjs | null, Dayjs | null] | null>(null);
  const [data, setData] = useState<Page<QueryLogSummary>>();
  const [loading, setLoading] = useState(false);

  const load = useCallback(async () => {
    setLoading(true);
    try {
      setData(await queryLogApi.search(filter));
    } catch (e) {
      message.error(errorMessage(e));
    } finally {
      setLoading(false);
    }
  }, [filter, message]);

  useEffect(() => {
    void load();
  }, [load]);

  useEffect(() => {
    queryLogApi.facets().then(setFacets).catch(() => setFacets(undefined));
  }, []);

  /** Sets filters right away (dropdowns, dates, clicked cells); text boxes wait for apply(). */
  const set = (patch: QueryLogFilter) => setFilter((f) => ({ ...f, ...patch, page: 0 }));
  const apply = () =>
    set({
      api: draft.api?.trim() || undefined,
      path: draft.path?.trim() || undefined,
      username: draft.username?.trim() || undefined,
      requestId: draft.requestId?.trim() || undefined,
      text: draft.text?.trim() || undefined,
      minDurationMs: draft.minDurationMs ?? undefined,
    });
  const setDraftAndFilter = (patch: Draft) => {
    setDraft((d) => ({ ...d, ...patch }));
    set(patch);
  };
  const reset = () => {
    setDraft({});
    setRange(null);
    setFilter({ page: 0, size: PAGE_SIZE });
  };
  const lastMinutes = (minutes: number) => {
    const from = dayjs().subtract(minutes, 'minute');
    setRange([from, null]);
    set({ from: from.toISOString(), to: undefined });
  };

  const prefixes = useMemo(
    () => apiPrefixes((facets?.apis ?? []).filter((a) => !filter.service || a.service === filter.service)),
    [facets, filter.service],
  );
  const typed = (draft.api ?? '').trim().toLowerCase();
  const apiOptions = prefixes
    .filter((p) => !typed || p.value.toLowerCase().includes(typed))
    .slice(0, 50)
    .map((p) => ({
      value: p.value,
      label: (
        <div style={{ display: 'flex', justifyContent: 'space-between', gap: 12 }}>
          <span>{p.value}</span>
          <Typography.Text type="secondary" style={{ fontSize: 12 }}>
            {p.api ? `${p.api.httpMethod ?? ''} ${p.api.pathPattern ?? ''}`.trim() : `${p.count} API`}
          </Typography.Text>
        </div>
      ),
    }));

  const columns: ColumnsType<QueryLogSummary> = [
    {
      title: 'Thời điểm',
      dataIndex: 'occurredAt',
      width: 100,
      render: (v: string) => (
        <Tooltip title={dayjs(v).format('DD/MM/YYYY HH:mm:ss.SSS')}>{dayjs(v).format('HH:mm:ss DD/MM')}</Tooltip>
      ),
    },
    {
      title: 'Module',
      dataIndex: 'service',
      width: 130,
      responsive: ['lg'],
      render: (v: string) => <a onClick={() => set({ service: v })}>{v}</a>,
    },
    {
      title: 'API',
      key: 'api',
      width: 270,
      render: (_, q) => (
        <div>
          {q.apiName ? (
            <a onClick={() => setDraftAndFilter({ api: q.apiName })}>
              <Typography.Text code>{q.apiName}</Typography.Text>
            </a>
          ) : (
            '—'
          )}
          <div>
            <Typography.Text type="secondary" style={{ fontSize: 12 }}>
              {`${q.httpMethod ?? ''} ${q.path ?? ''}`}
            </Typography.Text>
          </div>
        </div>
      ),
    },
    {
      title: 'Câu lệnh',
      key: 'sql',
      render: (_, q) => (
        <div>
          <Typography.Text strong style={{ marginRight: 8 }}>
            {q.queryCount} câu
          </Typography.Text>
          {q.statementTypes.map((t) => (
            <Tag key={t} color={TYPE_COLORS[t]}>
              {t}
            </Tag>
          ))}
          <div style={{ marginTop: 4 }}>
            {q.tables.slice(0, MAX_TABLES).map((t) => (
              <Tag key={t} style={{ cursor: 'pointer' }} onClick={() => set({ table: t })}>
                {t}
              </Tag>
            ))}
            {q.tables.length > MAX_TABLES && (
              <Tooltip title={q.tables.slice(MAX_TABLES).join(', ')}>
                <Tag>+{q.tables.length - MAX_TABLES}</Tag>
              </Tooltip>
            )}
          </div>
        </div>
      ),
    },
    {
      title: 'ms',
      dataIndex: 'durationMs',
      width: 60,
      align: 'right',
      render: (v: number) => (v >= 100 ? <Typography.Text type="danger">{v}</Typography.Text> : v),
    },
    {
      title: 'Người dùng',
      dataIndex: 'username',
      width: 120,
      responsive: ['md'],
      render: (v?: string) => (v ? <a onClick={() => setDraftAndFilter({ username: v })}>{v}</a> : '—'),
    },
    {
      title: 'Request',
      dataIndex: 'requestId',
      responsive: ['xl'],
      width: 110,
      render: (v?: string) =>
        v ? (
          <Tooltip title="Lọc theo request này">
            <a onClick={() => setDraftAndFilter({ requestId: v })}>{v.slice(0, 8)}…</a>
          </Tooltip>
        ) : (
          '—'
        ),
    },
    {
      title: 'Kết quả',
      key: 'result',
      width: 90,
      render: (_, q) =>
        q.success ? (
          <Tag color="success">{q.httpStatus ?? 'OK'}</Tag>
        ) : (
          <Tooltip title={q.error}>
            <Tag color="error">Lỗi</Tag>
          </Tooltip>
        ),
    },
  ];

  const onEnter = { onPressEnter: apply };

  return (
    <Card>
      <Typography.Title level={4}>Nhật ký truy vấn</Typography.Title>
      <Typography.Paragraph type="secondary">
        Mỗi dòng là một thao tác của người dùng (tìm kiếm, xem, lưu…), mở ra để xem các câu SQL nó đã chạy. Tên API theo dạng <Typography.Text code>khu-vực.tài-nguyên.hành-động</Typography.Text>
        {' '}(ví dụ <Typography.Text code>admin.classes.list</Typography.Text>): gõ càng chi tiết thì kết quả càng
        hẹp, <Typography.Text code>admin</Typography.Text> → <Typography.Text code>admin.classes</Typography.Text> →{' '}
        <Typography.Text code>admin.classes.close</Typography.Text>.
      </Typography.Paragraph>
      <Row gutter={[16, 12]} align="top" style={{ marginBottom: 16 }}>
        <Col xs={24} md={12} xl={8}>
          <DatePicker.RangePicker
            showTime={{ format: 'HH:mm' }}
            format="DD/MM/YYYY HH:mm"
            allowEmpty={[true, true]}
            value={range}
            style={{ width: '100%' }}
            onChange={(value) => {
              const [from, to] = (value ?? [null, null]) as [Dayjs | null, Dayjs | null];
              setRange(value ? [from, to] : null);
              set({ from: from?.toISOString(), to: to?.toISOString() });
            }}
          />
          <div style={{ marginTop: 4, display: 'flex', gap: 4 }}>
            <Button size="small" onClick={() => lastMinutes(15)}>15 phút</Button>
            <Button size="small" onClick={() => lastMinutes(60)}>1 giờ</Button>
            <Button size="small" onClick={() => lastMinutes(24 * 60)}>24 giờ</Button>
          </div>
        </Col>
        <Col xs={24} sm={12} md={6} xl={4}>
          <Select
            allowClear
            placeholder="Module"
            value={filter.service}
            options={(facets?.services ?? []).map((s) => ({ value: s, label: s }))}
            style={{ width: '100%' }}
            onChange={(service?: string) => set({ service })}
          />
        </Col>
        <Col xs={24} sm={12} md={6} xl={6}>
          <AutoComplete
            allowClear
            placeholder="API (vd: admin.classes)"
            value={draft.api}
            options={apiOptions}
            style={{ width: '100%' }}
            onChange={(api?: string) => setDraft((d) => ({ ...d, api }))}
            onSelect={(api?: string) => setDraftAndFilter({ api })}
            onClear={() => setDraftAndFilter({ api: undefined })}
            onKeyDown={(e) => e.key === 'Enter' && apply()}
          />
        </Col>
        <Col xs={12} sm={6} md={4} xl={3}>
          <Select
            allowClear
            showSearch={false}
            placeholder="Method"
            value={filter.httpMethod}
            options={METHODS.map((m) => ({ value: m, label: m }))}
            style={{ width: '100%' }}
            onChange={(httpMethod?: string) => set({ httpMethod })}
          />
        </Col>
        <Col xs={12} sm={6} md={4} xl={3}>
          <Select
            allowClear
            showSearch={false}
            placeholder="Loại lệnh"
            value={filter.statementType}
            options={(facets?.statementTypes ?? ['SELECT', 'INSERT', 'UPDATE', 'DELETE', 'OTHER']).map((t) => ({
              value: t,
              label: t,
            }))}
            style={{ width: '100%' }}
            onChange={(statementType?: StatementType) => set({ statementType })}
          />
        </Col>
        <Col xs={12} sm={6} md={4} xl={4}>
          <Select
            allowClear
            placeholder="Bảng"
            value={filter.table}
            options={(facets?.tables ?? []).map((t) => ({ value: t, label: t }))}
            style={{ width: '100%' }}
            onChange={(table?: string) => set({ table })}
          />
        </Col>
        <Col xs={12} sm={6} md={4} xl={4}>
          <Select
            allowClear
            showSearch={false}
            placeholder="Kết quả"
            value={filter.success === undefined ? undefined : String(filter.success)}
            options={[
              { value: 'true', label: 'Thành công' },
              { value: 'false', label: 'Lỗi' },
            ]}
            style={{ width: '100%' }}
            onChange={(v?: string) => set({ success: v === undefined ? undefined : v === 'true' })}
          />
        </Col>
        <Col xs={24} sm={12} md={8} xl={4}>
          <Input
            allowClear
            placeholder="Đường dẫn (vd: /admin/classes)"
            value={draft.path}
            onChange={(e) => setDraft((d) => ({ ...d, path: e.target.value }))}
            {...onEnter}
          />
        </Col>
        <Col xs={12} sm={6} md={4} xl={4}>
          <Input
            allowClear
            placeholder="Người dùng"
            value={draft.username}
            onChange={(e) => setDraft((d) => ({ ...d, username: e.target.value }))}
            {...onEnter}
          />
        </Col>
        <Col xs={12} sm={6} md={4} xl={4}>
          <Input
            allowClear
            placeholder="Request ID"
            value={draft.requestId}
            onChange={(e) => setDraft((d) => ({ ...d, requestId: e.target.value }))}
            {...onEnter}
          />
        </Col>
        <Col xs={12} sm={6} md={4} xl={4}>
          <InputNumber
            min={0}
            placeholder="SQL chậm hơn (ms)"
            value={draft.minDurationMs}
            style={{ width: '100%' }}
            onChange={(v) => setDraft((d) => ({ ...d, minDurationMs: v ?? undefined }))}
            onPressEnter={apply}
          />
        </Col>
        <Col xs={24} md={12} xl={8}>
          <Input
            allowClear
            placeholder="Có chứa trong SQL (vd: failed_login_count)"
            value={draft.text}
            onChange={(e) => setDraft((d) => ({ ...d, text: e.target.value }))}
            {...onEnter}
          />
        </Col>
        <Col xs={24} md={12} xl={8} style={{ display: 'flex', gap: 8 }}>
          <Button type="primary" onClick={apply}>
            Tìm kiếm
          </Button>
          <Button onClick={reset}>Xóa bộ lọc</Button>
          <Button onClick={() => void load()}>Làm mới</Button>
        </Col>
      </Row>
      <Table
        rowKey="id"
        size="small"
        loading={loading}
        columns={columns}
        dataSource={data?.items}
        // Fixed widths: with automatic ones the long SQL line squeezes the other columns to a few letters.
        // The SQL column has no width and takes the rest.
        tableLayout="fixed"
        scroll={{ x: 1240 }}
        expandable={{ expandedRowRender: (q) => <ActionDetail id={q.id} /> }}
        pagination={{
          current: (data?.page ?? 0) + 1,
          pageSize: data?.size ?? PAGE_SIZE,
          total: data?.totalElements ?? 0,
          showSizeChanger: false,
          showTotal: (total) => `${total} thao tác`,
          onChange: (page) => setFilter((f) => ({ ...f, page: page - 1 })),
        }}
      />
    </Card>
  );
}
