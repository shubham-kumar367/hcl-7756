import { useId } from 'react';

const STAR_PATH =
  'M12 2.25l2.95 5.98 6.6.96-4.78 4.65 1.13 6.57L12 17.3l-5.9 3.11 1.13-6.57L2.45 9.19l6.6-.96L12 2.25z';

interface StarRatingProps {
  value: number | null | undefined;
  count?: number;
  size?: number;
  showText?: boolean;
  emptyText?: string;
}

export function StarRating({
  value,
  count,
  size = 16,
  showText = true,
  emptyText = 'No ratings yet',
}: StarRatingProps) {
  const uid = useId().replace(/:/g, '');
  const hasRatings = value !== null && value !== undefined && (count === undefined || count > 0);
  const clamped = hasRatings ? Math.max(0, Math.min(5, value)) : 0;

  const accessibleLabel = hasRatings
    ? count !== undefined
      ? `${clamped.toFixed(1)} out of 5, ${count} ${count === 1 ? 'rating' : 'ratings'}`
      : `${clamped.toFixed(1)} out of 5`
    : emptyText;

  return (
    <span className="md-star-rating" aria-label={accessibleLabel}>
      <span className="md-star-row" aria-hidden="true">
        {[1, 2, 3, 4, 5].map((star) => {
          const fillRatio = Math.max(0, Math.min(1, clamped - (star - 1)));
          const pct = Math.round(fillRatio * 100);
          const gradId = `star-${uid}-${star}`;

          return (
            <svg
              key={star}
              width={size}
              height={size}
              viewBox="0 0 24 24"
              className="md-star-icon"
              data-fill-pct={pct}
            >
              <defs>
                <linearGradient id={gradId} x1="0%" y1="0%" x2="100%" y2="0%">
                  <stop offset={`${pct}%`} stopColor="var(--md-star-filled)" />
                  <stop offset={`${pct}%`} stopColor="var(--md-star-empty)" />
                </linearGradient>
              </defs>
              <path
                d={STAR_PATH}
                fill={`url(#${gradId})`}
                stroke="var(--md-star-filled)"
                strokeOpacity={pct > 0 ? 0.85 : 0.35}
                strokeWidth="1.2"
              />
            </svg>
          );
        })}
      </span>
      {showText && (
        <span className="small fw-semibold">
          {hasRatings ? (
            <>
              <span>{clamped.toFixed(1)}</span>
              {count !== undefined && <span className="text-muted fw-normal"> ({count})</span>}
            </>
          ) : (
            <span className="text-muted fw-normal">{emptyText}</span>
          )}
        </span>
      )}
    </span>
  );
}
