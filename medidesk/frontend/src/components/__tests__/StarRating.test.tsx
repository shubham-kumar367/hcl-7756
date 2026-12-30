import { useState } from 'react';
import { fireEvent, render, screen } from '@testing-library/react';
import { describe, expect, it, vi } from 'vitest';
import { StarRating } from '../StarRating';
import { StarRatingInput } from '../StarRatingInput';

describe('StarRating & StarRatingInput', () => {
  it('renders fractional star fill percentages and accessible text for 4.6 out of 5', () => {
    const { container } = render(<StarRating value={4.6} count={23} />);

    expect(screen.getByLabelText('4.6 out of 5, 23 ratings')).toBeInTheDocument();
    expect(screen.getByText('4.6')).toBeInTheDocument();
    expect(screen.getByText('(23)')).toBeInTheDocument();

    const stars = Array.from(container.querySelectorAll('svg[data-fill-pct]'));
    expect(stars.map((s) => s.getAttribute('data-fill-pct'))).toEqual([
      '100',
      '100',
      '100',
      '100',
      '60',
    ]);
  });

  it('renders "No ratings yet" when rating count is 0', () => {
    render(<StarRating value={null} count={0} />);
    expect(screen.getByText('No ratings yet')).toBeInTheDocument();
    expect(screen.getByLabelText('No ratings yet')).toBeInTheDocument();
  });

  it('supports keyboard navigation (ArrowRight, ArrowLeft, Home, End) on StarRatingInput', () => {
    const spy = vi.fn();
    function Harness() {
      const [val, setVal] = useState(2);
      return (
        <StarRatingInput
          value={val}
          onChange={(next) => {
            setVal(next);
            spy(next);
          }}
        />
      );
    }

    render(<Harness />);
    const star2 = screen.getByRole('radio', { name: '2 stars' });
    star2.focus();

    fireEvent.keyDown(star2, { key: 'ArrowRight' });
    expect(spy).toHaveBeenLastCalledWith(3);

    const star3 = screen.getByRole('radio', { name: '3 stars' });
    fireEvent.keyDown(star3, { key: 'End' });
    expect(spy).toHaveBeenLastCalledWith(5);

    const star5 = screen.getByRole('radio', { name: '5 stars' });
    fireEvent.keyDown(star5, { key: 'Home' });
    expect(spy).toHaveBeenLastCalledWith(1);

    const star1 = screen.getByRole('radio', { name: '1 star' });
    fireEvent.keyDown(star1, { key: 'ArrowLeft' });
    expect(spy).toHaveBeenLastCalledWith(5);
  });
});
