import { KeyboardEvent, useRef } from 'react';

const STAR_PATH =
  'M12 2.25l2.95 5.98 6.6.96-4.78 4.65 1.13 6.57L12 17.3l-5.9 3.11 1.13-6.57L2.45 9.19l6.6-.96L12 2.25z';

interface StarRatingInputProps {
  value: number;
  onChange: (rating: number) => void;
  disabled?: boolean;
  label?: string;
  size?: number;
}

export function StarRatingInput({
  value,
  onChange,
  disabled = false,
  label = 'Consultation rating',
  size = 26,
}: StarRatingInputProps) {
  const buttonRefs = useRef<(HTMLButtonElement | null)[]>([]);

  const selectAndFocus = (next: number) => {
    const bounded = Math.max(1, Math.min(5, next));
    onChange(bounded);
    buttonRefs.current[bounded - 1]?.focus();
  };

  const handleKeyDown = (star: number, e: KeyboardEvent<HTMLButtonElement>) => {
    if (disabled) return;
    if (e.key === 'ArrowRight' || e.key === 'ArrowUp') {
      e.preventDefault();
      selectAndFocus(star < 5 ? star + 1 : 1);
    } else if (e.key === 'ArrowLeft' || e.key === 'ArrowDown') {
      e.preventDefault();
      selectAndFocus(star > 1 ? star - 1 : 5);
    } else if (e.key === 'Home') {
      e.preventDefault();
      selectAndFocus(1);
    } else if (e.key === 'End') {
      e.preventDefault();
      selectAndFocus(5);
    } else if (e.key === ' ' || e.key === 'Enter') {
      e.preventDefault();
      onChange(star);
    }
  };

  return (
    <div
      className="md-star-input-group"
      role="radiogroup"
      aria-label={label}
    >
      {[1, 2, 3, 4, 5].map((star) => {
        const isSelected = value === star;
        const isFilled = value >= star;
        const tabIndex = value >= 1 && value <= 5 ? (isSelected ? 0 : -1) : star === 1 ? 0 : -1;

        return (
          <button
            key={star}
            ref={(el) => {
              buttonRefs.current[star - 1] = el;
            }}
            type="button"
            role="radio"
            aria-checked={isSelected}
            aria-label={`${star} ${star === 1 ? 'star' : 'stars'}`}
            tabIndex={tabIndex}
            disabled={disabled}
            className="md-star-input-btn"
            onClick={() => onChange(star)}
            onKeyDown={(e) => handleKeyDown(star, e)}
          >
            <svg width={size} height={size} viewBox="0 0 24 24" aria-hidden="true">
              <path
                d={STAR_PATH}
                fill={isFilled ? 'var(--md-star-filled)' : 'var(--md-star-empty)'}
                stroke="var(--md-star-filled)"
                strokeOpacity={isFilled ? 0.95 : 0.4}
                strokeWidth="1.2"
              />
            </svg>
          </button>
        );
      })}
      <span className="small text-muted ms-2">
        {value >= 1 ? `${value} / 5` : 'Select a rating'}
      </span>
    </div>
  );
}
