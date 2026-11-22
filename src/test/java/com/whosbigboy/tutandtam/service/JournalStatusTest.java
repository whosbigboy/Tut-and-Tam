package com.whosbigboy.tutandtam.service;

import com.whosbigboy.tutandtam.entity.TourJournal;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class JournalStatusTest {

    private TourJournal journal(Integer status, Instant start) {
        TourJournal journal = new TourJournal();
        journal.setStatus(status);
        journal.setStartDate(start);
        return journal;
    }

    @Test
    void resolve_marksLatePlannedEventAsMissed() {
        TourJournal journal = journal(0, Instant.now().minusSeconds(3600));
        assertThat(JournalStatus.resolve(journal, Instant.now())).isEqualTo(JournalStatus.MISSED);
    }

    @Test
    void resolve_keepsExplicitStatus() {
        TourJournal journal = journal(1, Instant.now().plusSeconds(3600));
        assertThat(JournalStatus.resolve(journal, Instant.now())).isEqualTo(JournalStatus.DONE);
        assertThat(JournalStatus.resolve(journal, Instant.now()).color()).isEqualTo("blue");
    }

    @Test
    void resolve_defaultsToPlannedForFutureEvent() {
        TourJournal journal = journal(null, Instant.now().plusSeconds(7200));
        assertThat(JournalStatus.resolve(journal, Instant.now())).isEqualTo(JournalStatus.PLANNED);
        assertThat(JournalStatus.resolve(journal, Instant.now()).color()).isEqualTo("green");
    }

    @Test
    void eventTypeLabel_mapsKnownTypes() {
        assertThat(JournalStatus.eventTypeLabel(0)).isEqualTo("Трансфер");
        assertThat(JournalStatus.eventTypeLabel(4)).isEqualTo("Активность");
        assertThat(JournalStatus.eventTypeLabel(99)).isEqualTo("Другое");
    }
}
