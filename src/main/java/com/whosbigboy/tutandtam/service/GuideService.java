package com.whosbigboy.tutandtam.service;

import com.whosbigboy.tutandtam.dto.TouristDtos;
import com.whosbigboy.tutandtam.entity.GroupEntity;
import com.whosbigboy.tutandtam.entity.Guide;
import com.whosbigboy.tutandtam.exception.ConflictException;
import com.whosbigboy.tutandtam.exception.NotFoundException;
import com.whosbigboy.tutandtam.repository.GuideRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional
public class GuideService {

    private static final Logger log = LoggerFactory.getLogger(GuideService.class);

    private final GuideRepository guideRepository;
    private final GroupSupport groupSupport;
    private final NotificationGateway gateway;

    public GuideService(GuideRepository guideRepository, GroupSupport groupSupport, NotificationGateway gateway) {
        this.guideRepository = guideRepository;
        this.groupSupport = groupSupport;
        this.gateway = gateway;
    }

    @Transactional(readOnly = true)
    public Guide requireGuide(String guideId) {
        return guideRepository.findById(guideId).orElseThrow(() -> new NotFoundException("Гид не найден"));
    }

    @Transactional(readOnly = true)
    public TouristDtos.GroupInfoResponse getOwnGroup(String guideId) {
        return groupSupport.groupInfo(groupSupport.activeGroupForGuide(requireGuide(guideId).getId()));
    }

    @Transactional(readOnly = true)
    public TouristDtos.TourInfoResponse getOwnTour(String guideId) {
        return groupSupport.tourInfo(groupSupport.activeGroupForGuide(requireGuide(guideId).getId()));
    }

    /**
     * Массовая рассылка по группе. Сообщение уходит через бота всем привязанным чатам,
     * а список получателей возвращается в ответе, чтобы гид видел охват.
     */
    public TouristDtos.BroadcastResponse broadcast(String guideId, String message) {
        Guide guide = requireGuide(guideId);
        GroupEntity group = groupSupport.activeGroupForGuide(guide.getId());
        List<String> chatIds = groupSupport.chatIdsOf(group);
        int count = groupSupport.memberships(group).size();

        List<TouristDtos.BroadcastRecipient> recipients = groupSupport.touristsOf(group).stream()
                .map(tourist -> new TouristDtos.BroadcastRecipient(tourist.getSocialId(), tourist.getFio()))
                .toList();

        String text = "Сообщение от гида " + guide.getFio() + ":\n" + message;
        boolean delivered = gateway.send(new NotificationGateway.Notification("BROADCAST", text, chatIds,
                List.of(), null));
        log.info("Guide {} broadcast to {} chats ({} members)", guide.getId(), chatIds.size(), count);
        return new TouristDtos.BroadcastResponse(count, recipients, delivered ? "sent" : "queued");
    }

    public void linkSocialId(String guideId, String socialId) {
        Guide guide = requireGuide(guideId);
        guideRepository.findBySocialId(socialId)
                .filter(other -> !other.getId().equals(guideId))
                .ifPresent(other -> {
                    throw new ConflictException("Этот аккаунт соцсети уже привязан к другому гиду");
                });
        guide.setSocialId(socialId);
        guideRepository.save(guide);
    }
}
