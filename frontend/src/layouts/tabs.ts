import type { Location } from 'react-router-dom';

/** One open screen in the tab bar. The key is its path; the location also keeps its query string. */
export interface PageTab {
  key: string;
  label: string;
  location: Location;
}

/** Opens a tab at the end, or updates the location of the one already open for that path. */
export function openTab(tabs: PageTab[], tab: PageTab): PageTab[] {
  return tabs.some((t) => t.key === tab.key) ? tabs.map((t) => (t.key === tab.key ? tab : t)) : [...tabs, tab];
}

/** The tab to show after closing the active one: its right neighbour, else the left one. */
export function neighbourOf(tabs: PageTab[], key: string): PageTab | undefined {
  const index = tabs.findIndex((t) => t.key === key);
  return index < 0 ? undefined : (tabs[index + 1] ?? tabs[index - 1]);
}
