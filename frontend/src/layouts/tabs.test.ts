import { describe, expect, it } from 'vitest';
import { neighbourOf, openTab, type PageTab } from './tabs';

const tab = (key: string, search = ''): PageTab => ({
  key,
  label: key,
  location: { pathname: key, search, hash: '', state: null, key: 'k' } as PageTab['location'],
});

describe('page tabs', () => {
  it('opens a new screen as the last tab', () => {
    expect(openTab([tab('/a')], tab('/b')).map((t) => t.key)).toEqual(['/a', '/b']);
  });

  it('reuses the open tab of a path, in place, with its latest query', () => {
    const tabs = openTab([tab('/a'), tab('/b')], tab('/a', '?tab=x'));
    expect(tabs.map((t) => t.key)).toEqual(['/a', '/b']);
    expect(tabs[0].location.search).toBe('?tab=x');
  });

  it('moves to the right neighbour when a tab closes, or the left one for the last tab', () => {
    const tabs = [tab('/a'), tab('/b'), tab('/c')];
    expect(neighbourOf(tabs, '/b')?.key).toBe('/c');
    expect(neighbourOf(tabs, '/c')?.key).toBe('/b');
    expect(neighbourOf([tab('/a')], '/a')).toBeUndefined();
  });
});
