package com.whosbigboy.tutandtam.service;

import com.whosbigboy.tutandtam.dto.AuthDtos;
import com.whosbigboy.tutandtam.dto.TouristDtos;
import com.whosbigboy.tutandtam.entity.Feedback;
import com.whosbigboy.tutandtam.entity.GroupEntity;
import com.whosbigboy.tutandtam.entity.Guide;
import com.whosbigboy.tutandtam.entity.Tour;
import com.whosbigboy.tutandtam.entity.TourJournal;
import com.whosbigboy.tutandtam.entity.Tourist;
import com.whosbigboy.tutandtam.exception.BadRequestException;
import com.whosbigboy.tutandtam.exception.ConflictException;
import com.whosbigboy.tutandtam.exception.NotFoundException;
import com.whosbigboy.tutandtam.repository.FeedbackRepository;
import com.whosbigboy.tutandtam.repository.GuideRepository;
import com.whosbigboy.tutandtam.repository.TourJournalRepository;
import com.whosbigboy.tutandtam.repository.TourRepository;
import com.whosbigboy.tutandtam.repository.TouristRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Сценарии туриста. Все методы принимают внутренний id из JWT (claim sub),
 * поэтому турист физически не может запросить данные другого человека.
 */
@Service
@Transactional
public class TouristService {

    private static final Logger log = LoggerFactory.getLogger(TouristService.class);

    private final TouristRepository touristRepository;
    private final GuideRepository guideRepository;
    private final TourRepository tourRepository;
    private final TourJournalRepository journalRepository;
    private final FeedbackRepository feedbackRepository;
    private final GroupSupport groupSupport;
    private final SupportService supportService;

    public TouristService(TouristRepository touristRepository,
                          GuideRepository guideRepository,
                          TourRepository tourRepository,
                          TourJournalRepository journalRepository,
                          FeedbackRepository feedbackRepository,
                          GroupSupport groupSupport,
                          SupportService supportService) {
        this.touristRepository = touristRepository;
        this.guideRepository = guideRepository;
        this.tourRepository = tourRepository;
        this.journalRepository = journalRepository;
        this.feedbackRepository = feedbackRepository;
        this.groupSupport = groupSupport;
        this.supportService = supportService;
    }

    @Transactional(readOnly = true)
    public Tourist requireTourist(String touristId) {
        return touristRepository.findById(touristId)
                .orElseThrow(() -> new NotFoundException("Турист не найден"));
    }

    @Transactional(readOnly = true)
    public AuthDtos.TouristIdentity profile(String touristId) {
        Tourist tourist = requireTourist(touristId);
        return new AuthDtos.TouristIdentity(tourist.getId(), tourist.getFio());
    }

    @Transactional(readOnly = true)
    public TouristDtos.GroupInfoResponse getGroupInfo(String touristId) {
        return groupSupport.groupInfo(groupSupport.activeGroupForTourist(requireTourist(touristId).getId()));
    }

    @Transactional(readOnly = true)
    public TouristDtos.TourInfoResponse getTourInfo(String touristId) {
        return groupSupport.tourInfo(groupSupport.activeGroupForTourist(requireTourist(touristId).getId()));
    }

    @Transactional(readOnly = true)
    public TouristDtos.GuideContactResponse getGuideContact(String touristId) {
        GroupEntity group = groupSupport.activeGroupForTourist(requireTourist(touristId).getId());
        if (group.getGuideId() == null) {
            throw new NotFoundException("К группе не привязан гид");
        }
        Guide guide = guideRepository.findById(group.getGuideId())
                .orElseThrow(() -> new NotFoundException("Гид не найден"));
        return new TouristDtos.GuideContactResponse(guide.getId(), guide.getFio(), guide.getPhoneNumber(),
                guide.getSocialId());
    }

    public void sendSupportMessage(String touristId, String message) {
        Tourist tourist = requireTourist(touristId);
        GroupEntity group = groupSupport.activeGroupForTourist(tourist.getId());
        supportService.create(tourist, group, message);
    }

    public Feedback submitFeedback(String touristId, AuthDtos.FeedbackRequest request) {
        if (request.rating() == null || request.rating() < 1 || request.rating() > 5) {
            throw new BadRequestException("Оценка должна быть от 1 до 5");
        }
        Tourist tourist = requireTourist(touristId);
        GroupEntity group = groupSupport.activeGroupForTourist(tourist.getId());
        if (request.tourId() == null || !request.tourId().equals(group.getTourId())) {
            throw new BadRequestException("Турист не привязан к указанному туру");
        }
        if (feedbackRepository.existsByTouristIdAndTourId(tourist.getId(), request.tourId())) {
            throw new ConflictException("Отзыв по этому туру уже оставлен");
        }
        Tour tour = tourRepository.findById(request.tourId())
                .orElseThrow(() -> new NotFoundException("Тур не найден"));
        ensureTourFinished(tour);

        Feedback feedback = new Feedback();
        feedback.setId(UUID.randomUUID().toString());
        feedback.setTouristId(tourist.getId());
        feedback.setTourId(request.tourId());
        feedback.setRating(request.rating());
        feedback.setText(request.text());
        feedback.setSubmittedAt(Instant.now());
        log.info("Feedback saved for tourist {} tour {}", tourist.getId(), request.tourId());
        return feedbackRepository.save(feedback);
    }

    /** Привязка telegram chat id к туристу (вызывается ботом после входа). */
    public void linkSocialId(String touristId, String socialId) {
        Tourist tourist = requireTourist(touristId);
        touristRepository.findBySocialId(socialId)
                .filter(other -> !other.getId().equals(touristId))
                .ifPresent(other -> {
                    throw new ConflictException("Этот аккаунт соцсети уже привязан к другому туристу");
                });
        tourist.setSocialId(socialId);
        touristRepository.save(tourist);
    }

    @Transactional(readOnly = true)
    public List<Feedback> feedbackOf(String touristId) {
        Tourist tourist = requireTourist(touristId);
        GroupEntity group = groupSupport.activeGroupForTourist(tourist.getId());
        return group.getTourId() == null ? List.of()
                : feedbackRepository.findByTourIdAndTouristIdOrderBySubmittedAtDesc(group.getTourId(),
                        tourist.getId());
    }

    private void ensureTourFinished(Tour tour) {
        Instant now = Instant.now();
        if (tour.getFinishDate() != null && tour.getFinishDate().isAfter(now)) {
            throw new BadRequestException("Оставить отзыв можно только после завершения тура");
        }
        if (tour.getFinishDate() == null) {
            TourJournal last = journalRepository.findFirstByTourIdOrderByFinishDateDesc(tour.getId()).orElse(null);
            if (last == null || last.getFinishDate() == null || last.getFinishDate().isAfter(now)) {
                throw new BadRequestException("Оставить отзыв можно только после завершения тура");
            }
        }
    }
}
