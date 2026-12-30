package com.medidesk.scheduling.entity;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;

@Entity
@Table(name = "doctor_rating_summary")
public class DoctorRatingSummary {

    @Id
    @Column(name = "doctor_id")
    private Long doctorId;

    @Column(name = "rating_count", nullable = false)
    private Integer ratingCount = 0;

    @Column(name = "rating_sum", nullable = false)
    private Integer ratingSum = 0;

    @Column(name = "average_rating", precision = 3, scale = 2)
    private BigDecimal averageRating;

    @Column(name = "count_1", nullable = false)
    private Integer count1 = 0;

    @Column(name = "count_2", nullable = false)
    private Integer count2 = 0;

    @Column(name = "count_3", nullable = false)
    private Integer count3 = 0;

    @Column(name = "count_4", nullable = false)
    private Integer count4 = 0;

    @Column(name = "count_5", nullable = false)
    private Integer count5 = 0;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    public DoctorRatingSummary() {
    }

    public DoctorRatingSummary(Long doctorId) {
        this.doctorId = doctorId;
    }

    @PrePersist
    @PreUpdate
    void onTouch() {
        updatedAt = LocalDateTime.now();
    }

    /**
     * Adjusts aggregate count, sum, star histogram, and 1-decimal rounded averageRating.
     */
    public void recordRatingDelta(Integer oldRating, Integer newRating) {
        if (oldRating != null) {
            ratingCount = Math.max(0, ratingCount - 1);
            ratingSum = Math.max(0, ratingSum - oldRating);
            incrementStarCount(oldRating, -1);
        }
        if (newRating != null) {
            ratingCount = ratingCount + 1;
            ratingSum = ratingSum + newRating;
            incrementStarCount(newRating, 1);
        }
        if (ratingCount <= 0) {
            ratingCount = 0;
            ratingSum = 0;
            averageRating = null;
        } else {
            averageRating = BigDecimal.valueOf(ratingSum)
                    .divide(BigDecimal.valueOf(ratingCount), 1, RoundingMode.HALF_UP)
                    .setScale(2, RoundingMode.UNNECESSARY);
        }
        updatedAt = LocalDateTime.now();
    }

    private void incrementStarCount(int star, int delta) {
        switch (star) {
            case 1 -> count1 = Math.max(0, count1 + delta);
            case 2 -> count2 = Math.max(0, count2 + delta);
            case 3 -> count3 = Math.max(0, count3 + delta);
            case 4 -> count4 = Math.max(0, count4 + delta);
            case 5 -> count5 = Math.max(0, count5 + delta);
            default -> throw new IllegalArgumentException("Star rating must be between 1 and 5");
        }
    }

    public Long getDoctorId() {
        return doctorId;
    }

    public void setDoctorId(Long doctorId) {
        this.doctorId = doctorId;
    }

    public Integer getRatingCount() {
        return ratingCount;
    }

    public void setRatingCount(Integer ratingCount) {
        this.ratingCount = ratingCount;
    }

    public Integer getRatingSum() {
        return ratingSum;
    }

    public void setRatingSum(Integer ratingSum) {
        this.ratingSum = ratingSum;
    }

    public BigDecimal getAverageRating() {
        return averageRating;
    }

    public void setAverageRating(BigDecimal averageRating) {
        this.averageRating = averageRating;
    }

    public Integer getCount1() {
        return count1;
    }

    public void setCount1(Integer count1) {
        this.count1 = count1;
    }

    public Integer getCount2() {
        return count2;
    }

    public void setCount2(Integer count2) {
        this.count2 = count2;
    }

    public Integer getCount3() {
        return count3;
    }

    public void setCount3(Integer count3) {
        this.count3 = count3;
    }

    public Integer getCount4() {
        return count4;
    }

    public void setCount4(Integer count4) {
        this.count4 = count4;
    }

    public Integer getCount5() {
        return count5;
    }

    public void setCount5(Integer count5) {
        this.count5 = count5;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }
}
