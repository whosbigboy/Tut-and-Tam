package com.whosbigboy.tutandtam.dto;

import java.time.Instant;
import java.util.List;

public final class TouristDtos {
    private TouristDtos() {
    }

    public record GroupInfoResponse(
            String groupId,
            String groupName,
            Integer participants,
            String tourId,
            String tourName,
            List<AuthDtos.TouristIdentity> members
    ) {
    }

    public record TourInfoResponse(
            String tourId,
            String tourName,
            String description,
            String direction,
            Boolean active,
            Instant startDate,
            Instant finishDate,
            TourEventStatus nextEvent,
            Integer progressPercent,
            List<TourEventStatus> events
    ) {
    }

    public record TourEventStatus(
            String eventName,
            Instant eventDate,
            Integer status,
            String statusLabel,
            String colorStatus
    ) {
    }

    public record GuideContactResponse(
            String guideId,
            String guideFio,
            String guidePhone,
            String guideSocialId
    ) {
    }

    public record BroadcastRecipient(String chatId, String fio) {
    }

    public record FeedbackResponse(String id, String tourId, Integer rating, String text, Instant submittedAt) {
    }

    public record BroadcastResponse(int recipients, List<BroadcastRecipient> deliveredTo, String status) {
    }
}
