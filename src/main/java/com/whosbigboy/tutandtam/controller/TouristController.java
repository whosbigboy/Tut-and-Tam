package com.whosbigboy.tutandtam.controller;

import com.whosbigboy.tutandtam.dto.AuthDtos;
import com.whosbigboy.tutandtam.dto.TouristDtos;
import com.whosbigboy.tutandtam.entity.Feedback;
import com.whosbigboy.tutandtam.service.TouristService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Личный кабинет туриста. Идентификатор берётся только из JWT (/me),
 * поэтому чужие данные запросить нельзя.
 */
@RestController
@RequestMapping("/api/tourists")
@Validated
@PreAuthorize("hasRole('TOURIST')")
public class TouristController {

    private final TouristService touristService;

    public TouristController(TouristService touristService) {
        this.touristService = touristService;
    }

    @GetMapping("/me")
    public AuthDtos.TouristIdentity me(Authentication authentication) {
        return touristService.profile(authentication.getName());
    }

    @GetMapping("/me/group")
    public TouristDtos.GroupInfoResponse myGroup(Authentication authentication) {
        return touristService.getGroupInfo(authentication.getName());
    }

    @GetMapping("/me/tour")
    public TouristDtos.TourInfoResponse myTour(Authentication authentication) {
        return touristService.getTourInfo(authentication.getName());
    }

    @GetMapping("/me/guide-contact")
    public TouristDtos.GuideContactResponse guideContact(Authentication authentication) {
        return touristService.getGuideContact(authentication.getName());
    }

    @PostMapping("/me/support")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void support(Authentication authentication, @Valid @RequestBody AuthDtos.SupportRequest request) {
        touristService.sendSupportMessage(authentication.getName(), request.message());
    }

    @PostMapping("/me/feedback")
    @ResponseStatus(HttpStatus.CREATED)
    public TouristDtos.FeedbackResponse feedback(Authentication authentication,
                                                 @Valid @RequestBody AuthDtos.FeedbackRequest request) {
        Feedback feedback = touristService.submitFeedback(authentication.getName(), request);
        return new TouristDtos.FeedbackResponse(feedback.getId(), feedback.getTourId(), feedback.getRating(),
                feedback.getText(), feedback.getSubmittedAt());
    }

    @GetMapping("/me/feedback")
    public List<TouristDtos.FeedbackResponse> myFeedback(Authentication authentication) {
        return touristService.feedbackOf(authentication.getName()).stream()
                .map(item -> new TouristDtos.FeedbackResponse(item.getId(), item.getTourId(), item.getRating(),
                        item.getText(), item.getSubmittedAt()))
                .toList();
    }

    @PostMapping("/me/social-id")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void linkSocialId(Authentication authentication, @Valid @RequestBody AuthDtos.SocialIdRequest request) {
        touristService.linkSocialId(authentication.getName(), request.socialId());
    }
}
