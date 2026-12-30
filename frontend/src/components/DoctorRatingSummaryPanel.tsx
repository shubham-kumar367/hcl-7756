import { useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { MessageSquare } from 'lucide-react';
import { Card, ListGroup } from 'react-bootstrap';
import { extractApiErrorMessage } from '../api/axiosClient';
import { feedbackApi } from '../api/feedbackApi';
import { EmptyState } from './EmptyState';
import { ErrorAlert } from './ErrorAlert';
import { Loader } from './Loader';
import { Pagination } from './Pagination';
import { StarRating } from './StarRating';

interface DoctorRatingSummaryPanelProps {
  doctorId: number;
  title?: string;
  pageSize?: number;
}

export function DoctorRatingSummaryPanel({
  doctorId,
  title,
  pageSize = 5,
}: DoctorRatingSummaryPanelProps) {
  const [page, setPage] = useState(0);

  const ratingQuery = useQuery({
    queryKey: ['doctor-rating', doctorId],
    queryFn: () => feedbackApi.getDoctorRating(doctorId),
    enabled: doctorId > 0,
  });

  const commentsQuery = useQuery({
    queryKey: ['doctor-feedback', doctorId, page, pageSize],
    queryFn: () => feedbackApi.getPublicDoctorFeedback(doctorId, { page, size: pageSize }),
    enabled: doctorId > 0,
  });

  const rating = ratingQuery.data;
  const totalCount = rating?.ratingCount ?? 0;

  return (
    <div className="d-flex flex-column gap-3">
      {title && <h2 className="h5 fw-bold mb-0">{title}</h2>}

      {ratingQuery.error && (
        <ErrorAlert
          message={extractApiErrorMessage(ratingQuery.error, 'Failed to load doctor rating')}
          onRetry={() => ratingQuery.refetch()}
        />
      )}

      {ratingQuery.isLoading ? (
        <Loader variant="cards" rows={1} label="Loading rating summary..." />
      ) : (
        <Card>
          <Card.Body className="p-4">
            <div className="d-flex flex-column flex-md-row align-items-md-center gap-4">
              <div className="text-center text-md-start" style={{ minWidth: '10.5rem' }}>
                <div className="fs-2 fw-bold lh-1 mb-2">
                  {rating && totalCount > 0 && rating.averageRating !== null
                    ? rating.averageRating.toFixed(1)
                    : 'No ratings yet'}
                </div>
                <StarRating value={rating?.averageRating ?? null} count={totalCount} />
              </div>

              <div className="flex-grow-1 d-flex flex-column gap-2">
                {[5, 4, 3, 2, 1].map((star) => {
                  const starCount = rating?.distribution?.[String(star)] ?? 0;
                  const pct = totalCount > 0 ? Math.round((starCount / totalCount) * 100) : 0;
                  return (
                    <div key={star} className="d-flex align-items-center gap-2 small">
                      <span style={{ width: '3rem' }} className="fw-medium">
                        {star} ★
                      </span>
                      <div
                        className="md-rating-bar-track"
                        role="progressbar"
                        aria-valuenow={pct}
                        aria-valuemin={0}
                        aria-valuemax={100}
                        aria-label={`${star} star ratings: ${starCount}`}
                      >
                        <div className="md-rating-bar-fill" style={{ width: `${pct}%` }} />
                      </div>
                      <span style={{ width: '2.5rem' }} className="text-end text-muted">
                        {starCount}
                      </span>
                    </div>
                  );
                })}
              </div>
            </div>
          </Card.Body>
        </Card>
      )}

      <Card>
        <Card.Header className="fw-semibold py-3 px-4 d-flex align-items-center justify-content-between">
          <span className="d-inline-flex align-items-center gap-2">
            <MessageSquare size={16} aria-hidden="true" />
            <span>Patient Reviews</span>
          </span>
          {commentsQuery.data && (
            <span className="small text-muted">{commentsQuery.data.totalElements} visible</span>
          )}
        </Card.Header>

        {commentsQuery.error && (
          <Card.Body>
            <ErrorAlert
              message={extractApiErrorMessage(commentsQuery.error, 'Failed to load comments')}
              onRetry={() => commentsQuery.refetch()}
            />
          </Card.Body>
        )}

        {commentsQuery.isLoading ? (
          <Loader variant="table" rows={3} label="Loading patient reviews..." />
        ) : commentsQuery.data && commentsQuery.data.content.length === 0 ? (
          <EmptyState
            icon={<MessageSquare size={22} />}
            title="No patient reviews yet"
            message="Anonymized patient comments will appear here after completed consultations."
          />
        ) : (
          <ListGroup variant="flush">
            {commentsQuery.data?.content.map((item) => (
              <ListGroup.Item key={item.id} className="px-4 py-3">
                <div className="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-1">
                  <div className="d-flex align-items-center gap-2">
                    <StarRating value={item.rating} showText={false} size={14} />
                    <span className="small fw-semibold">{item.authorLabel}</span>
                  </div>
                  <span className="small text-muted">
                    {item.createdAt ? item.createdAt.slice(0, 10) : ''}
                  </span>
                </div>
                <p className="mb-0 small">
                  {item.comment ? item.comment : <span className="text-muted">Rated without comment.</span>}
                </p>
              </ListGroup.Item>
            ))}
          </ListGroup>
        )}
      </Card>

      {commentsQuery.data && (
        <Pagination
          page={commentsQuery.data.number}
          totalPages={commentsQuery.data.totalPages}
          onPageChange={setPage}
        />
      )}
    </div>
  );
}
