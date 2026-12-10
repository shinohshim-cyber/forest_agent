import { useState } from 'react';
import { listForests } from '../api/forestApi';
import { useApp } from './AppContext';
import { useResource } from './useResource';

export function useForestController() {
  const { sample } = useApp();
  const [query, setQuery] = useState('');
  const [search, setSearch] = useState('');
  const [page, setPage] = useState(0);
  const resource = useResource(`forests:${sample}:${search}:${page}`, signal => listForests(sample, search, page, signal));
  return { ...resource, query, setQuery, page, setPage, search: () => { setPage(0); setSearch(query.trim()); } };
}
