/**
 * Pagination — renders Prev / page numbers / Next for PageResponse objects.
 * Props: page (0-based, as returned by the backend), totalPages, onPage.
 */
export default function Pagination({ page, totalPages, onPage }) {
  if (!totalPages || totalPages <= 1) return null;

  // Show at most 5 page buttons around the current page.
  const pages = [];
  const start = Math.max(0, Math.min(page - 2, totalPages - 5));
  for (let i = start; i < Math.min(start + 5, totalPages); i++) pages.push(i);

  return (
    <div className="pagination">
      <button disabled={page === 0} onClick={() => onPage(page - 1)}>
        ← Prev
      </button>
      {pages.map((p) => (
        <button
          key={p}
          className={p === page ? 'page-active' : ''}
          onClick={() => onPage(p)}
        >
          {p + 1}
        </button>
      ))}
      <button disabled={page >= totalPages - 1} onClick={() => onPage(page + 1)}>
        Next →
      </button>
    </div>
  );
}
