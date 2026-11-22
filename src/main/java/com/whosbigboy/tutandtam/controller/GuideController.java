package com.whosbigboy.tutandtam.controller;

import com.whosbigboy.tutandtam.dto.AuthDtos;
import com.whosbigboy.tutandtam.dto.TouristDtos;
import com.whosbigboy.tutandtam.service.GuideService;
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

@RestController
@RequestMapping("/api/guides")
@Validated
@PreAuthorize("hasRole('GUIDE')")
public class GuideController {

    private final GuideService guideService;

    public GuideController(GuideService guideService) {
        this.guideService = guideService;
    }

    @GetMapping("/me/group")
    public TouristDtos.GroupInfoResponse myGroup(Authentication authentication) {
        return guideService.getOwnGroup(authentication.getName());
    }

    @GetMapping("/me/tour")
    public TouristDtos.TourInfoResponse myTour(Authentication authentication) {
        return guideService.getOwnTour(authentication.getName());
    }

    @PostMapping("/me/broadcast")
    public TouristDtos.BroadcastResponse broadcast(Authentication authentication,
                                                    @Valid @RequestBody AuthDtos.SupportRequest request) {
        return guideService.broadcast(authentication.getName(), request.message());
    }

    @PostMapping("/me/social-id")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void linkSocialId(Authentication authentication, @Valid @RequestBody AuthDtos.SocialIdRequest request) {
        guideService.linkSocialId(authentication.getName(), request.socialId());
    }
}
