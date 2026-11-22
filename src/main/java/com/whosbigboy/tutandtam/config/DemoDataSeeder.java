package com.whosbigboy.tutandtam.config;

import com.whosbigboy.tutandtam.entity.Contract;
import com.whosbigboy.tutandtam.entity.EventEntity;
import com.whosbigboy.tutandtam.entity.Feedback;
import com.whosbigboy.tutandtam.entity.GroupEntity;
import com.whosbigboy.tutandtam.entity.Guide;
import com.whosbigboy.tutandtam.entity.Manager;
import com.whosbigboy.tutandtam.entity.MemberList;
import com.whosbigboy.tutandtam.entity.Tour;
import com.whosbigboy.tutandtam.entity.TourJournal;
import com.whosbigboy.tutandtam.entity.Tourist;
import com.whosbigboy.tutandtam.entity.TouristsGroup;
import com.whosbigboy.tutandtam.repository.ContractRepository;
import com.whosbigboy.tutandtam.repository.EventRepository;
import com.whosbigboy.tutandtam.repository.FeedbackRepository;
import com.whosbigboy.tutandtam.repository.GroupRepository;
import com.whosbigboy.tutandtam.repository.GuideRepository;
import com.whosbigboy.tutandtam.repository.ManagerRepository;
import com.whosbigboy.tutandtam.repository.MemberListRepository;
import com.whosbigboy.tutandtam.repository.TourJournalRepository;
import com.whosbigboy.tutandtam.repository.TourRepository;
import com.whosbigboy.tutandtam.repository.TouristRepository;
import com.whosbigboy.tutandtam.repository.TouristsGroupRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

/**
 * Демонстрационные данные (идемпотентно: выполняется только на пустой БД).
 * Пароли: manager@tutandtam.ru / manager123, guide@tutandtam.ru / guide123.
 * Номера договоров: CN-2026-001, CN-2026-002.
 */
@Component
@ConditionalOnProperty(name = "app.seed.enabled", havingValue = "true", matchIfMissing = true)
public class DemoDataSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);

    private final ManagerRepository managerRepository;
    private final GuideRepository guideRepository;
    private final TourRepository tourRepository;
    private final EventRepository eventRepository;
    private final TourJournalRepository journalRepository;
    private final GroupRepository groupRepository;
    private final TouristRepository touristRepository;
    private final TouristsGroupRepository membersRepository;
    private final ContractRepository contractRepository;
    private final MemberListRepository memberListRepository;
    private final FeedbackRepository feedbackRepository;
    private final PasswordEncoder passwordEncoder;

    public DemoDataSeeder(ManagerRepository managerRepository, GuideRepository guideRepository,
                          TourRepository tourRepository, EventRepository eventRepository,
                          TourJournalRepository journalRepository, GroupRepository groupRepository,
                          TouristRepository touristRepository, TouristsGroupRepository membersRepository,
                          ContractRepository contractRepository, MemberListRepository memberListRepository,
                          FeedbackRepository feedbackRepository, PasswordEncoder passwordEncoder) {
        this.managerRepository = managerRepository;
        this.guideRepository = guideRepository;
        this.tourRepository = tourRepository;
        this.eventRepository = eventRepository;
        this.journalRepository = journalRepository;
        this.groupRepository = groupRepository;
        this.touristRepository = touristRepository;
        this.membersRepository = membersRepository;
        this.contractRepository = contractRepository;
        this.memberListRepository = memberListRepository;
        this.feedbackRepository = feedbackRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (managerRepository.count() > 0) {
            log.info("Demo data already present, seeding skipped");
            return;
        }
        Instant now = Instant.now();

        Manager manager = manager("00000000-0000-0000-0000-000000000001", "Анна Морозова",
                "manager@tutandtam.ru", "manager123", "90000000001");
        Guide guide = guide("00000000-0000-0000-0000-000000000011", "Игорь Ветров",
                "guide@tutandtam.ru", "guide123", "90000000002");

        Tour altai = tour("00000000-0000-0000-0000-000000000101", "Алтай: тропа к Белухе",
                "Пять дней в горах Алтая: перевалы, кедровые леса и ночёвки у костра.",
                "Горный Алтай", new BigDecimal("78000.00"), now.plus(2, ChronoUnit.DAYS),
                now.plus(9, ChronoUnit.DAYS), 12, true);
        Tour karelia = tour("00000000-0000-0000-0000-000000000102", "Карелия: шхеры и водопады",
                "Ладожские шхеры, водопад Кивач и рускеальские мраморы.",
                "Карелия", new BigDecimal("54000.00"), now.minus(7, ChronoUnit.DAYS),
                now.minus(1, ChronoUnit.DAYS), 10, false);
        Tour dagestan = tour("00000000-0000-0000-0000-000000000103", "Дагестан: дорога орлов",
                "Сулакский каньон, древний Дербент и солёное озеро Баскунчак.",
                "Дагестан", new BigDecimal("62000.00"), now.plus(21, ChronoUnit.DAYS),
                now.plus(28, ChronoUnit.DAYS), 14, true);

        EventEntity transfer = event("00000000-0000-0000-0000-000000000201", "Трансфер из аэропорта",
                at(now, 2, 10, 0), 90, 0);
        EventEntity camp = event("00000000-0000-0000-0000-000000000202", "Завтрак в лагере",
                at(now, 3, 8, 0), 60, 2);
        EventEntity trek = event("00000000-0000-0000-0000-000000000203", "Треккинг к водопаду",
                at(now, 3, 10, 30), 240, 4);
        EventEntity dinner = event("00000000-0000-0000-0000-000000000204", "Ужин у костра",
                at(now, 3, 19, 0), 120, 2);
        EventEntity summit = event("00000000-0000-0000-0000-000000000205", "Восхождение на смотровую",
                at(now, 4, 7, 30), 300, 4);
        EventEntity bath = event("00000000-0000-0000-0000-000000000206", "Баня и отдых",
                at(now, 5, 17, 0), 150, 3);
        EventEntity kivach = event("00000000-0000-0000-0000-000000000207", "Водопад Кивач",
                at(now, -5, 11, 0), 180, 1);
        EventEntity canyon = event("00000000-0000-0000-0000-000000000208", "Сулакский каньон",
                at(now, 22, 9, 30), 300, 1);

        journal("00000000-0000-0000-0000-000000000601", altai, transfer, 0, transfer.getDatetime());
        journal("00000000-0000-0000-0000-000000000602", altai, camp, 0, camp.getDatetime());
        journal("00000000-0000-0000-0000-000000000603", altai, trek, 0, trek.getDatetime());
        journal("00000000-0000-0000-0000-000000000604", altai, dinner, 0, dinner.getDatetime());
        journal("00000000-0000-0000-0000-000000000605", altai, summit, 0, summit.getDatetime());
        journal("00000000-0000-0000-0000-000000000606", altai, bath, 0, bath.getDatetime());
        journal("00000000-0000-0000-0000-000000000607", karelia, kivach, 1,
                kivach.getDatetime(), now.minus(3, ChronoUnit.DAYS).plus(7, ChronoUnit.HOURS));
        journal("00000000-0000-0000-0000-000000000608", dagestan, canyon, 0, canyon.getDatetime());

        Tourist maria = tourist("00000000-0000-0000-0000-000000000401", "Иванова Мария Сергеевна",
                "m.ivanova@example.com", "9001112233", now.minus(120, ChronoUnit.DAYS));
        Tourist alexey = tourist("00000000-0000-0000-0000-000000000402", "Петров Алексей Иванович",
                "a.petrov@example.com", "9002223344", now.minus(90, ChronoUnit.DAYS));
        Tourist olga = tourist("00000000-0000-0000-0000-000000000403", "Сидорова Ольга Павловна",
                "o.sidorova@example.com", "9003334455", now.minus(60, ChronoUnit.DAYS));
        Tourist dmitry = tourist("00000000-0000-0000-0000-000000000404", "Кузнецов Дмитрий Олегович",
                "d.kuznetsov@example.com", "9004445566", now.minus(30, ChronoUnit.DAYS));

        Contract first = contract("00000000-0000-0000-0000-000000000501", "CN-2026-001", maria, alexey, olga);
        Contract second = contract("00000000-0000-0000-0000-000000000502", "CN-2026-002", dmitry);

        GroupEntity cedar = group("00000000-0000-0000-0000-000000000301", "Группа «Кедр»", altai, guide, manager,
                now.minus(10, ChronoUnit.DAYS));
        GroupEntity wave = group("00000000-0000-0000-0000-000000000302", "Группа «Волна»", karelia, guide, manager,
                now.minus(20, ChronoUnit.DAYS));

        member(cedar, maria);
        member(cedar, alexey);
        member(cedar, olga);
        member(cedar, dmitry);
        member(wave, maria);

        Feedback feedback = new Feedback();
        feedback.setId("00000000-0000-0000-0000-000000000701");
        feedback.setTouristId(maria.getId());
        feedback.setTourId(karelia.getId());
        feedback.setRating(5);
        feedback.setText("Отличная поездка: шхеры прекрасны, гид внимательный.");
        feedback.setSubmittedAt(now.minus(6, ChronoUnit.HOURS));
        feedbackRepository.save(feedback);

        log.info("Demo data seeded: contracts {} and {}, туров {}, групп {}, участников {}",
                first.getNumHash(), second.getNumHash(),
                tourRepository.count(), groupRepository.count(), membersRepository.count());
    }

    private Manager manager(String id, String fio, String email, String password, String phone) {
        Manager manager = new Manager();
        manager.setId(id);
        manager.setFio(fio);
        manager.setEmail(email);
        manager.setPasswordHash(passwordEncoder.encode(password));
        manager.setPhoneNumber(phone);
        return managerRepository.save(manager);
    }

    private Guide guide(String id, String fio, String email, String password, String phone) {
        Guide guide = new Guide();
        guide.setId(id);
        guide.setFio(fio);
        guide.setEmail(email);
        guide.setPasswordHash(passwordEncoder.encode(password));
        guide.setPhoneNumber(phone);
        return guideRepository.save(guide);
    }

    private Tour tour(String id, String name, String description, String direction, BigDecimal price,
                      Instant start, Instant finish, int capacity, boolean active) {
        Tour tour = new Tour();
        tour.setId(id);
        tour.setName(name);
        tour.setDescription(description);
        tour.setDirection(direction);
        tour.setPrice(price);
        tour.setStartDate(start);
        tour.setFinishDate(finish);
        tour.setCapacity(capacity);
        tour.setActive(active);
        return tourRepository.save(tour);
    }

    private static Instant at(Instant base, int plusDays, int hour, int minute) {
        return base.plus(plusDays, ChronoUnit.DAYS)
                .atZone(java.time.ZoneId.systemDefault())
                .toLocalDate()
                .atTime(hour, minute)
                .atZone(java.time.ZoneId.systemDefault())
                .toInstant();
    }

    private EventEntity event(String id, String name, Instant when, int duration, int type) {
        EventEntity event = new EventEntity();
        event.setId(id);
        event.setName(name);
        event.setDatetime(when);
        event.setDuration(duration);
        event.setType(type);
        return eventRepository.save(event);
    }

    private void journal(String id, Tour tour, EventEntity event, int status, Instant startDate) {
        journal(id, tour, event, status, startDate, startDate.plus(Duration.ofMinutes(event.getDuration())));
    }

    private void journal(String id, Tour tour, EventEntity event, int status, Instant startDate, Instant finishDate) {
        TourJournal journal = new TourJournal();
        journal.setId(id);
        journal.setTourId(tour.getId());
        journal.setEventId(event.getId());
        journal.setStatus(status);
        journal.setStartDate(startDate);
        journal.setFinishDate(finishDate);
        journal.setReminderSent(false);
        journalRepository.save(journal);
    }

    private Tourist tourist(String id, String fio, String email, String phone, Instant createdAt) {
        Tourist tourist = new Tourist();
        tourist.setId(id);
        tourist.setFio(fio);
        tourist.setEmail(email);
        tourist.setPhoneNumber(phone);
        tourist.setCreatedAt(createdAt);
        tourist.setMedicalType(0);
        return touristRepository.save(tourist);
    }

    private Contract contract(String id, String number, Tourist... tourists) {
        Contract contract = new Contract();
        contract.setId(id);
        contract.setNumHash(number);
        contractRepository.save(contract);
        for (Tourist tourist : tourists) {
            MemberList member = new MemberList();
            member.setId(java.util.UUID.randomUUID().toString());
            member.setContractId(id);
            member.setTouristId(tourist.getId());
            memberListRepository.save(member);
        }
        return contract;
    }

    private GroupEntity group(String id, String name, Tour tour, Guide guide, Manager manager, Instant created) {
        GroupEntity group = new GroupEntity();
        group.setId(id);
        group.setName(name);
        group.setTourId(tour.getId());
        group.setGuideId(guide.getId());
        group.setManagerId(manager.getId());
        group.setCreationDatetime(created);
        return groupRepository.save(group);
    }

    private void member(GroupEntity group, Tourist tourist) {
        TouristsGroup member = new TouristsGroup();
        member.setId(java.util.UUID.randomUUID().toString());
        member.setGroupId(group.getId());
        member.setTouristId(tourist.getId());
        member.setNumberOfParticipants(1);
        membersRepository.save(member);
    }
}
