import { Card, Empty, Segmented } from 'antd';
import { useEffect, useState } from 'react';
import { familyApi } from '../../api/endpoints';
import { useAsync } from '../../hooks/useAsync';

const KEY = 'family.studentId';

/** The family's children and the one being viewed; the choice is kept while moving between pages. */
export function useChild() {
  const { data: students, loading } = useAsync(familyApi.students, []);
  const [studentId, setStudentIdState] = useState<string | undefined>(() => sessionStorage.getItem(KEY) ?? undefined);
  const setStudentId = (id: string) => {
    sessionStorage.setItem(KEY, id);
    setStudentIdState(id);
  };
  // Runs again each time this page's tab is shown: another tab may have switched to another child.
  useEffect(() => setStudentIdState(sessionStorage.getItem(KEY) ?? undefined), []);
  useEffect(() => {
    if (students && students.length > 0 && !students.some((s) => s.id === studentId)) setStudentId(students[0].id);
  }, [students, studentId]);
  const student = students?.find((s) => s.id === studentId);

  const picker =
    students && students.length > 1 ? (
      <Segmented
        block
        value={studentId}
        onChange={(value) => setStudentId(value as string)}
        options={students.map((s) => ({ value: s.id, label: s.fullName }))}
      />
    ) : null;

  const empty = loading ? (
    <Card loading />
  ) : !students || students.length === 0 ? (
    <Card>
      <Empty description="Tài khoản chưa được gắn với học sinh nào. Vui lòng liên hệ trung tâm." />
    </Card>
  ) : null;

  return { students, student, studentId: student?.id, picker, empty };
}
