package com.alcovia.tools.auth;

import com.alcovia.tools.model.Caller;
import com.alcovia.tools.model.FaqEntry;
import com.alcovia.tools.model.Role;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FaqVisibilityTest {

    private static final Caller TEEN = new Caller("ST001", Role.TEEN);
    private static final Caller PARENT = new Caller("P001", Role.PARENT);
    private static final Caller COACH = new Caller("C01", Role.COACH);

    @Test
    void anEntryForEveryoneIsVisibleToEveryRole() {
        FaqEntry entry = faq("F001", "all");

        assertTrue(FaqVisibility.isVisibleTo(entry, TEEN));
        assertTrue(FaqVisibility.isVisibleTo(entry, PARENT));
        assertTrue(FaqVisibility.isVisibleTo(entry, COACH));
    }

    @Test
    void anInternalEntryIsVisibleOnlyToACoach() {
        FaqEntry entry = faq("F020", "internal");

        assertFalse(FaqVisibility.isVisibleTo(entry, TEEN));
        assertFalse(FaqVisibility.isVisibleTo(entry, PARENT));
        assertTrue(FaqVisibility.isVisibleTo(entry, COACH));
    }

    @Test
    void anUnrecognisedOrMissingAudienceIsTreatedAsInternal() {
        FaqEntry unknownAudience = faq("F900", "staff");
        FaqEntry missingAudience = faq("F901", null);

        assertFalse(FaqVisibility.isVisibleTo(unknownAudience, PARENT));
        assertFalse(FaqVisibility.isVisibleTo(missingAudience, TEEN));
        assertTrue(FaqVisibility.isVisibleTo(unknownAudience, COACH));
    }

    @Test
    void noCallerSeesAnything() {
        FaqEntry entry = faq("F001", "all");

        assertFalse(FaqVisibility.isVisibleTo(entry, null));
        assertFalse(FaqVisibility.isVisibleTo(null, COACH));
    }

    @Test
    void filteringKeepsTheSourceOrder() {
        List<FaqEntry> entries = List.of(
                faq("F001", "all"),
                faq("F020", "internal"),
                faq("F021", "internal"),
                faq("F002", "all"));

        assertEquals(List.of("F001", "F002"), FaqVisibility.visibleOnly(entries, PARENT).stream()
                .map(FaqEntry::faqId)
                .toList());
        assertEquals(List.of("F001", "F020", "F021", "F002"), FaqVisibility.visibleOnly(entries, COACH).stream()
                .map(FaqEntry::faqId)
                .toList());
    }

    private static FaqEntry faq(String faqId, String audience) {
        return new FaqEntry(faqId, "Question?", "Answer.", "general", "2026-01-01", audience);
    }
}
