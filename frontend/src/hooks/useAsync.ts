import { App } from 'antd';
import { useCallback, useContext, useEffect, useState } from 'react';
import { errorMessage } from '../api/errors';
import { DetailClosedContext } from '../components/DetailModal';

/**
 * Loads data on mount and whenever deps change; shows a toast on error. Also reloads when a detail popup closes, so
 * the screen behind it shows what changed there while keeping its own state (filters, page).
 */
export function useAsync<T>(load: () => Promise<T>, deps: unknown[]) {
  const { message } = App.useApp();
  const [data, setData] = useState<T>();
  const [loading, setLoading] = useState(false);
  const detailClosed = useContext(DetailClosedContext);

  const reload = useCallback(async () => {
    setLoading(true);
    try {
      setData(await load());
    } catch (e) {
      message.error(errorMessage(e));
    } finally {
      setLoading(false);
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps -- the caller's deps, plus popup closes
  }, [...deps, detailClosed]);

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
