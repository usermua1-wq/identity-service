import { App } from 'antd';
import { useCallback, useEffect, useState } from 'react';
import { errorMessage } from '../api/errors';

/** Loads data on mount and whenever deps change; shows a toast on error. */
export function useAsync<T>(load: () => Promise<T>, deps: unknown[]) {
  const { message } = App.useApp();
  const [data, setData] = useState<T>();
  const [loading, setLoading] = useState(false);

  const reload = useCallback(async () => {
    setLoading(true);
    try {
      setData(await load());
    } catch (e) {
      message.error(errorMessage(e));
    } finally {
      setLoading(false);
    }
  }, deps);

  useEffect(() => {
    void reload();
  }, [reload]);

  return { data, loading, reload };
}

/** Runs an action, shows success or the error, then calls after(). */
export function useRunner() {
  const { message } = App.useApp();
  return async (action: () => Promise<unknown>, success: string, after?: () => unknown) => {
    try {
      await action();
      message.success(success);
      await after?.();
      return true;
    } catch (e) {
      message.error(errorMessage(e));
      return false;
    }
  };
}
