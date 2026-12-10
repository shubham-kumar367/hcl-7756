import { Pagination as BsPagination } from 'react-bootstrap';

interface PaginationProps {
  page: number;
  totalPages: number;
  onPageChange: (nextPage: number) => void;
}

export function Pagination({ page, totalPages, onPageChange }: PaginationProps) {
  if (totalPages <= 1) return null;

  const items = [];
  for (let i = 0; i < totalPages; i++) {
    items.push(
      <BsPagination.Item key={i} active={i === page} onClick={() => onPageChange(i)}>
        {i + 1}
      </BsPagination.Item>
    );
  }

  return (
    <BsPagination className="mt-3 justify-content-center">
      <BsPagination.Prev disabled={page === 0} onClick={() => onPageChange(page - 1)} />
      {items}
      <BsPagination.Next disabled={page + 1 >= totalPages} onClick={() => onPageChange(page + 1)} />
    </BsPagination>
  );
}
