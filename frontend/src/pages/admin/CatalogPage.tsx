import { Alert, App, Button, Card, Form, Input, InputNumber, Modal, Space, Table, Tabs, Tag, Typography } from 'antd';
import { Select } from '../../components/Select';
import type { ColumnsType } from 'antd/es/table';
import { useEffect, useState } from 'react';
import { catalogApi } from '../../api/endpoints';
import { errorMessage } from '../../api/errors';
import type { Room, SubjectGrade } from '../../api/types';
import { useAsync, useRunner } from '../../hooks/useAsync';

interface Item {
  id: string;
  name: string;
  capacity?: number;
  grade?: SubjectGrade | null;
}

interface Values {
  name: string;
  capacity: number;
  grade?: SubjectGrade | null;
}

const GRADES: SubjectGrade[] = ['THCS', 'THPT'];

interface CatalogKind {
  title: string;
  withCapacity: boolean;
  /** Subjects and levels: the school stage THCS/THPT (added beyond the spec). */
  withGrade?: boolean;
  gradeHelp?: string;
  list: () => Promise<Item[]>;
  create: (values: Values) => Promise<unknown>;
  update: (id: string, values: Values) => Promise<unknown>;
  remove: (id: string) => Promise<unknown>;
}

const KINDS: Record<'subjects' | 'levels' | 'rooms' | 'schools', CatalogKind> = {
  subjects: {
    title: 'Môn học',
    withCapacity: false,
    withGrade: true,
    list: catalogApi.subjects,
    create: (v) => catalogApi.createSubject(v.name, v.grade),
    update: (id, v) => catalogApi.updateSubject(id, v.name, v.grade),
    remove: catalogApi.deleteSubject,
  },
  levels: {
    title: 'Cấp độ',
    withCapacity: false,
    withGrade: true,
    gradeHelp: 'Lớp ở cấp độ này chỉ chọn được môn cùng cấp học. Bỏ trống: chọn được mọi môn.',
    list: catalogApi.levels,
    create: (v) => catalogApi.createLevel(v.name, v.grade),
    update: (id, v) => catalogApi.updateLevel(id, v.name, v.grade),
    remove: catalogApi.deleteLevel,
  },
  rooms: {
    title: 'Phòng học',
    withCapacity: true,
    list: catalogApi.rooms as () => Promise<Room[]>,
    create: (v) => catalogApi.createRoom(v),
    update: (id, v) => catalogApi.updateRoom(id, v),
    remove: catalogApi.deleteRoom,
  },
  // Not in the spec: students pick their school from this list instead of typing it.
  schools: {
    title: 'Trường học',
    withCapacity: false,
    list: catalogApi.schools,
    create: (v) => catalogApi.createSchool(v.name),
    update: (id, v) => catalogApi.updateSchool(id, v.name),
    remove: catalogApi.deleteSchool,
  },
};

/** AD-03: subjects, levels, rooms with capacity; plus the schools students attend. */
export function CatalogPage() {
  return (
    <Card>
      <Typography.Title level={4} style={{ marginTop: 0 }}>
        Danh mục
      </Typography.Title>
      <Tabs
        items={(Object.keys(KINDS) as (keyof typeof KINDS)[]).map((key) => ({
          key,
          label: KINDS[key].title,
          children: <CatalogTable kind={KINDS[key]} />,
        }))}
      />
    </Card>
  );
}

function CatalogTable({ kind }: { kind: CatalogKind }) {
  const { modal } = App.useApp();
  const run = useRunner();
  const { data, loading, reload } = useAsync(kind.list, [kind]);
  const [editing, setEditing] = useState<Item | 'new'>();

  const columns: ColumnsType<Item> = [
    { title: 'Tên', dataIndex: 'name' },
    ...(kind.withGrade
      ? [
          {
            title: 'Cấp học',
            dataIndex: 'grade',
            width: 140,
            filters: [...GRADES.map((g) => ({ text: g, value: g })), { text: 'Chung', value: '' }],
            onFilter: (value: unknown, item: Item) => (item.grade ?? '') === value,
            render: (grade?: SubjectGrade | null) =>
              grade ? <Tag color={grade === 'THCS' ? 'blue' : 'purple'}>{grade}</Tag> : <Typography.Text type="secondary">Chung</Typography.Text>,
          },
        ]
      : []),
    ...(kind.withCapacity ? [{ title: 'Sức chứa', dataIndex: 'capacity', width: 120 }] : []),
    {
      title: '',
      key: 'actions',
      width: 160,
      render: (_, item) => (
        <Space size={4}>
          <Button size="small" onClick={() => setEditing(item)}>
            Sửa
          </Button>
          <Button
            size="small"
            danger
            onClick={() =>
              modal.confirm({
                title: `Xóa "${item.name}"?`,
                content: 'Chỉ xóa được khi chưa có lớp học hoặc giáo viên nào dùng.',
                okText: 'Xóa',
                okButtonProps: { danger: true },
                cancelText: 'Hủy',
                onOk: () => run(() => kind.remove(item.id), 'Đã xóa.', reload),
              })
            }
          >
            Xóa
          </Button>
        </Space>
      ),
    },
  ];

  return (
    <>
      <Button type="primary" style={{ marginBottom: 12 }} onClick={() => setEditing('new')}>
        Thêm {kind.title.toLowerCase()}
      </Button>
      <Table
        rowKey="id"
        size="middle"
        loading={loading}
        columns={columns}
        dataSource={kind === KINDS.subjects ? byGrade(data) : data}
        pagination={false}
      />
      <CatalogModal
        kind={kind}
        item={editing}
        onClose={() => setEditing(undefined)}
        onSaved={async () => {
          setEditing(undefined);
          await reload();
        }}
      />
    </>
  );
}

/** Subjects grouped by stage (THCS, THPT, then those without one), by name inside a stage. */
function byGrade(items?: Item[]) {
  const rank = (g?: SubjectGrade | null) => (g ? GRADES.indexOf(g) : GRADES.length);
  return items && [...items].sort((a, b) => rank(a.grade) - rank(b.grade) || a.name.localeCompare(b.name, 'vi'));
}

function CatalogModal({
  kind,
  item,
  onClose,
  onSaved,
}: {
  kind: CatalogKind;
  item?: Item | 'new';
  onClose: () => void;
  onSaved: () => void;
}) {
  const [form] = Form.useForm<Values>();
  const [error, setError] = useState<string>();
  const [saving, setSaving] = useState(false);
  const { message } = App.useApp();

  useEffect(() => {
    if (item) {
      setError(undefined);
      form.setFieldsValue(
        item === 'new'
          ? { name: '', capacity: 20, grade: undefined }
          : { name: item.name, capacity: item.capacity ?? 20, grade: item.grade ?? undefined },
      );
    }
  }, [item, form]);

  const submit = async () => {
    const values = await form.validateFields();
    setSaving(true);
    setError(undefined);
    try {
      if (item === 'new') await kind.create(values);
      else if (item) await kind.update(item.id, values);
      message.success('Đã lưu.');
      onSaved();
    } catch (e) {
      setError(errorMessage(e));
    } finally {
      setSaving(false);
    }
  };

  return (
    <Modal
      open={!!item}
      title={item === 'new' ? `Thêm ${kind.title.toLowerCase()}` : `Sửa ${kind.title.toLowerCase()}`}
      okText="Lưu"
      cancelText="Hủy"
      confirmLoading={saving}
      onOk={submit}
      onCancel={onClose}
      forceRender
    >
      {error && <Alert type="error" title={error} showIcon style={{ marginBottom: 16 }} />}
      <Form form={form} name={`catalog-${kind.title}`} layout="vertical">
        <Form.Item label="Tên" name="name" rules={[{ required: true, whitespace: true, message: 'Vui lòng nhập tên' }]}>
          <Input />
        </Form.Item>
        {kind.withGrade && (
          <Form.Item label="Cấp học" name="grade" extra={kind.gradeHelp ?? 'Cùng một tên được có ở cả THCS và THPT. Bỏ trống: môn chung.'}>
            <Select allowClear placeholder="Chung" options={GRADES.map((g) => ({ value: g, label: g }))} />
          </Form.Item>
        )}
        {kind.withCapacity && (
          <Form.Item label="Sức chứa" name="capacity" rules={[{ required: true, message: 'Vui lòng nhập sức chứa' }]}>
            <InputNumber min={1} max={1000} style={{ width: '100%' }} />
          </Form.Item>
        )}
      </Form>
    </Modal>
  );
}
