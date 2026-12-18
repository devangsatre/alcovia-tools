package com.alcovia.tools.dataset;

import com.alcovia.tools.model.MetaInfo;
import com.alcovia.tools.model.Parent;
import com.alcovia.tools.model.Student;
import com.alcovia.tools.support.TestData;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DatasetLoaderTest {

    private static final MetaInfo META =
            new MetaInfo("2026-12-21T10:00:00+05:30", "Asia/Kolkata", "");

    @Test
    void loadsEveryDatasetFromTheDataDirectory() {
        SourceDataset dataset = TestData.sourceDataset();

        assertEquals(15, dataset.students().size());
        assertEquals(15, dataset.parents().size());
        assertEquals(3, dataset.coaches().size());
        assertEquals(68, dataset.sessions().size());
        assertEquals(14, dataset.roadmaps().size());
        assertEquals(57, dataset.progressLogs().size());
        assertEquals(24, dataset.faqs().size());
    }

    @Test
    void sourceSnapshotIsImmutable() {
        SourceDataset dataset = TestData.sourceDataset();

        assertThrows(UnsupportedOperationException.class, () -> dataset.students().add(null));
        assertThrows(UnsupportedOperationException.class, () -> dataset.sessions().add(null));
        assertThrows(UnsupportedOperationException.class, () -> dataset.faqs().add(null));
    }

    @Test
    void readsReferenceTimeAndTimezoneFromMetaJson() {
        SourceDataset dataset = TestData.sourceDataset();

        assertEquals(OffsetDateTime.parse("2026-12-21T10:00:00+05:30"), dataset.meta().referenceTime());
        assertEquals(ZoneId.of("Asia/Kolkata"), dataset.meta().zone());
    }

    @Test
    void unknownFieldsInTheSourceFilesAreIgnored() {
        SourceDataset dataset = TestData.sourceDataset();

        Parent parent = dataset.findParent("P001").orElseThrow();
        assertEquals(List.of("ST001"), parent.studentIds());
        assertTrue(dataset.findStudent("ST001").isPresent());
    }

    @Test
    void duplicateSessionRowsWithIdenticalContentAreCollapsed() {
        SourceDataset dataset = TestData.sourceDataset();

        long rowsForS057 = dataset.sessions().stream()
                .filter(session -> "S057".equals(session.sessionId()))
                .count();
        assertEquals(1, rowsForS057);
    }

    @Test
    void failsWhenTheDataDirectoryIsMissing() {
        DatasetLoader loader = new DatasetLoader("no-such-directory", TestData.jsonMapper());

        DatasetLoadingException error = assertThrows(DatasetLoadingException.class, loader::load);
        assertTrue(error.getMessage().contains("Data directory not found"));
    }

    @Test
    void failsWhenTwoRowsShareAnIdWithDifferentContent() {
        Student first = new Student("ST100", "First", 8, "C01", List.of(), "active", "2026-01-01", null);
        Student second = new Student("ST100", "Second", 9, "C01", List.of(), "active", "2026-01-01", null);

        DatasetLoadingException error = assertThrows(DatasetLoadingException.class,
                () -> new SourceDataset(META, List.of(first, second), List.of(), List.of(),
                        List.of(), List.of(), List.of(), List.of()));

        assertTrue(error.getMessage().contains("students.json"));
        assertTrue(error.getMessage().contains("ST100"));
    }
}
