import { Select as AntSelect } from 'antd';
import type { SelectProps } from 'antd';
import type { BaseOptionType, DefaultOptionType } from 'antd/es/select';

/** Lowercase without Vietnamese accents, so "toan" finds "Toán" and "dia ly" finds "Địa lý". */
export function foldText(text: string): string {
  return text
    .normalize('NFD')
    .replace(/[̀-ͯ]/g, '')
    .replace(/đ/g, 'd')
    .replace(/Đ/g, 'D')
    .toLowerCase()
    .trim();
}

/** Text of an option to search in: its label when that is text, otherwise its `searchText` or value. */
function optionText(option?: BaseOptionType): string {
  if (!option) return '';
  if (typeof option.label === 'string' || typeof option.label === 'number') return String(option.label);
  if (typeof option.searchText === 'string') return option.searchText;
  return String(option.value ?? '');
}

export function matchesOption(input: string, option?: BaseOptionType): boolean {
  return foldText(optionText(option)).includes(foldText(input));
}

type SearchConfig = Exclude<SelectProps['showSearch'], boolean | undefined>;

/**
 * Every dropdown in the app uses this instead of antd's Select (a test in `components/Select.test.ts` checks it).
 * It is searchable by default: typing filters the options by their label, ignoring case and accents.
 * - `showSearch={false}` turns typing off.
 * - `showSearch={{ filterOption: false, onSearch }}` searches on the server instead; anything given in
 *   `showSearch` overrides the defaults.
 * An option whose label isn't plain text can set `searchText` to be found.
 */
export function Select<V = any, O extends BaseOptionType = DefaultOptionType>({
  showSearch,
  ...props
}: SelectProps<V, O>) {
  const search: SelectProps<V, O>['showSearch'] =
    showSearch === false
      ? false
      : { filterOption: matchesOption as SearchConfig['filterOption'], ...(typeof showSearch === 'object' ? showSearch : {}) };
  return <AntSelect<V, O> showSearch={search} {...props} />;
}
