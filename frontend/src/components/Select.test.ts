import { describe, expect, it } from 'vitest';
import { foldText, matchesOption } from './Select';

describe('dropdown search', () => {
  it('ignores case and Vietnamese accents', () => {
    expect(foldText('Địa Lý')).toBe('dia ly');
    expect(matchesOption('toan', { value: '1', label: 'Toán (THCS)' })).toBe(true);
    expect(matchesOption('ĐỊA', { value: '2', label: 'Địa lí' })).toBe(true);
    expect(matchesOption('hoa', { value: '3', label: 'Ngữ văn' })).toBe(false);
  });

  it('uses searchText when the label is not text', () => {
    expect(matchesOption('an', { value: '1', label: null, searchText: 'Nguyễn An' })).toBe(true);
  });
});

// Guard: every dropdown must be the shared, searchable Select. Importing Select from antd directly fails here.
const sources = import.meta.glob<string>('../**/*.tsx', { query: '?raw', import: 'default', eager: true });

describe('dropdowns', () => {
  it('all import Select from components/Select, not from antd', () => {
    const offenders = Object.entries(sources)
      .filter(([file]) => file !== './Select.tsx')
      .filter(([, code]) => /import\s*\{[^}]*\bSelect\b[^}]*\}\s*from\s*'antd'/.test(code))
      .map(([file]) => file);
    expect(offenders).toEqual([]);
    expect(Object.keys(sources).length).toBeGreaterThan(20);
  });
});
