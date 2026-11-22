package com.whosbigboy.tutandtam.service;

import com.whosbigboy.tutandtam.dto.AuthDtos;
import com.whosbigboy.tutandtam.entity.Contract;
import com.whosbigboy.tutandtam.entity.Guide;
import com.whosbigboy.tutandtam.entity.Manager;
import com.whosbigboy.tutandtam.entity.MemberList;
import com.whosbigboy.tutandtam.entity.Tourist;
import com.whosbigboy.tutandtam.exception.BadRequestException;
import com.whosbigboy.tutandtam.repository.ContractRepository;
import com.whosbigboy.tutandtam.repository.GuideRepository;
import com.whosbigboy.tutandtam.repository.ManagerRepository;
import com.whosbigboy.tutandtam.repository.MemberListRepository;
import com.whosbigboy.tutandtam.repository.TourRepository;
import com.whosbigboy.tutandtam.repository.TouristRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class AuthService {

    private final ContractRepository contractRepository;
    private final MemberListRepository memberListRepository;
    private final TouristRepository touristRepository;
    private final GuideRepository guideRepository;
    private final ManagerRepository managerRepository;
    private final PasswordEncoder passwordEncoder;
    private final TourRepository tourRepository;
    private final JwtService jwtService;

    public AuthService(ContractRepository contractRepository,
                       MemberListRepository memberListRepository,
                       TouristRepository touristRepository,
                       GuideRepository guideRepository,
                       ManagerRepository managerRepository,
                       PasswordEncoder passwordEncoder,
                       TourRepository tourRepository,
                       JwtService jwtService) {
        this.contractRepository = contractRepository;
        this.memberListRepository = memberListRepository;
        this.touristRepository = touristRepository;
        this.guideRepository = guideRepository;
        this.managerRepository = managerRepository;
        this.passwordEncoder = passwordEncoder;
        this.tourRepository = tourRepository;
        this.jwtService = jwtService;
    }

    public AuthDtos.ContractAuthResponse checkContract(String contractNumber) {
        return contractRepository.findByNumHash(contractNumber.trim())
                .map(this::buildContractResponse)
                .orElseGet(() -> new AuthDtos.ContractAuthResponse(false, Collections.emptyList()));
    }

    public AuthDtos.LoginResponse authenticateGuide(String email, String password) {
        return guideRepository.findByEmail(email.trim().toLowerCase())
                .filter(guide -> passwordEncoder.matches(password, guide.getPasswordHash()))
                .map(guide -> new AuthDtos.LoginResponse(true, guide.getId(), guide.getFio(), "GUIDE",
                        jwtService.issue(guide.getId(), "GUIDE")))
                .orElseGet(() -> new AuthDtos.LoginResponse(false, null, null, null, null));
    }

    public AuthDtos.LoginResponse authenticateManager(String email, String password) {
        return managerRepository.findByEmail(email.trim().toLowerCase())
                .filter(manager -> passwordEncoder.matches(password, manager.getPasswordHash()))
                .map(manager -> new AuthDtos.LoginResponse(true, manager.getId(), manager.getFio(), "MANAGER",
                        jwtService.issue(manager.getId(), "MANAGER")))
                .orElseGet(() -> new AuthDtos.LoginResponse(false, null, null, null, null));
    }

    public AuthDtos.LoginResponse authenticateTourist(AuthDtos.TouristLoginRequest request) {
        Contract contract = contractRepository.findByNumHash(request.contractNumber().trim())
                .orElseThrow(() -> new BadRequestException("Контракт не найден"));
        boolean member = memberListRepository.findByContractId(contract.getId()).stream()
                .anyMatch(item -> request.touristId().equals(item.getTouristId()));
        if (!member) {
            throw new BadRequestException("Турист не входит в контракт");
        }
        Tourist tourist = touristRepository.findById(request.touristId())
                .orElseThrow(() -> new BadRequestException("Турист не найден"));
        return new AuthDtos.LoginResponse(true, tourist.getId(), tourist.getFio(), "TOURIST",
                jwtService.issue(tourist.getId(), "TOURIST"));
    }

    /** Публичный каталог активных туров для бота («Посмотреть туры»). */
    public List<Map<String, Object>> listPublicTours() {
        List<Map<String, Object>> result = new ArrayList<>();
        for (var tour : tourRepository.findByActiveTrue()) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("tourId", tour.getId());
            item.put("name", tour.getName());
            item.put("description", tour.getDescription());
            item.put("direction", tour.getDirection());
            item.put("price", tour.getPrice());
            item.put("startDate", tour.getStartDate());
            item.put("finishDate", tour.getFinishDate());
            result.add(item);
        }
        return result;
    }

    private AuthDtos.ContractAuthResponse buildContractResponse(Contract contract) {
        List<String> ids = memberListRepository.findByContractId(contract.getId()).stream()
                .map(MemberList::getTouristId)
                .distinct()
                .limit(8)
                .toList();
        Map<String, Tourist> touristsById = touristRepository.findByIdIn(ids).stream()
                .collect(Collectors.toMap(Tourist::getId, Function.identity()));
        List<AuthDtos.TouristIdentity> identities = ids.stream()
                .map(touristsById::get)
                .filter(java.util.Objects::nonNull)
                .map(tourist -> new AuthDtos.TouristIdentity(tourist.getId(), tourist.getFio()))
                .toList();
        return new AuthDtos.ContractAuthResponse(true, identities);
    }
}
