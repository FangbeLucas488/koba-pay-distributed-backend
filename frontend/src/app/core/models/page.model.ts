/** Paginated envelope returned by the backend. `page` is the zero-based page index. */
export interface PageResponse<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface PageQuery {
  /** Zero-based page index. */
  page: number;
  size: number;
}
