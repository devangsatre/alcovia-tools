package com.alcovia.tools.tool.impl;

import com.alcovia.tools.auth.AuthorizationService;
import com.alcovia.tools.dto.response.FaqResultsPayload;
import com.alcovia.tools.dto.view.FaqView;
import com.alcovia.tools.error.ErrorCode;
import com.alcovia.tools.error.ToolException;
import com.alcovia.tools.model.Caller;
import com.alcovia.tools.model.Role;
import com.alcovia.tools.service.DataStore;
import com.alcovia.tools.state.RuntimeStateManager;
import com.alcovia.tools.support.TestData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SearchFaqsToolTest {

    private SearchFaqsTool tool;
    private JsonMapper jsonMapper;

    @BeforeEach
    void setUp() {
        DataStore dataStore = TestData.dataStore(new RuntimeStateManager());
        tool = new SearchFaqsTool(dataStore, new AuthorizationService(dataStore));
        jsonMapper = TestData.jsonMapper();
    }

    @Test
    void theSampleQuestionRanksTheSessionLengthEntryFirst() {
        FaqResultsPayload payload = execute(new Caller("ST004", Role.TEEN),
                "{\"query\":\"how long is a mentor session\"}");

        assertEquals(List.of(new FaqView(
                "F004",
                "How long is a mentor session?",
                "A one-on-one mentor session is 45 minutes. Coach check-ins are 30 minutes.",
                "2026-02-11")), payload.results());
    }

    @Test
    void conflictingEntriesAreResolvedInFavourOfTheNewerOne() {
        FaqResultsPayload reschedule = execute(new Caller("P004", Role.PARENT),
                "{\"query\":\"how do i reschedule a session\"}");
        FaqResultsPayload refund = execute(new Caller("ST001", Role.TEEN),
                "{\"query\":\"What is the refund policy?\"}");

        assertEquals("F017", reschedule.results().get(0).faqId());
        assertTrue(reschedule.results().stream().noneMatch(result -> "F002".equals(result.faqId())));
        assertTrue(reschedule.results().get(0).answer().contains("12 hours"));

        assertEquals("F018", refund.results().get(0).faqId());
        assertTrue(refund.results().stream().noneMatch(result -> "F003".equals(result.faqId())));
        assertTrue(refund.results().get(0).answer().contains("14 days"));
    }

    @Test
    void parentsAndTeensNeverSeeInternalEntries() {
        Caller parent = new Caller("P001", Role.PARENT);
        Caller teen = new Caller("ST001", Role.TEEN);

        FaqResultsPayload discount = execute(parent, "{\"query\":\"retention discount\"}");
        FaqResultsPayload escalation = execute(teen, "{\"query\":\"escalation SLA\"}");

        assertTrue(discount.results().stream().noneMatch(result -> "F020".equals(result.faqId())));
        assertTrue(discount.results().stream().noneMatch(result -> "F021".equals(result.faqId())));
        assertTrue(discount.results().stream().allMatch(result -> !result.question().contains("retention")));
        assertTrue(escalation.results().isEmpty());
    }

    @Test
    void aCoachCanSeeInternalEntries() {
        Caller coach = new Caller("C01", Role.COACH);

        FaqResultsPayload discount = execute(coach, "{\"query\":\"retention discount\"}");
        FaqResultsPayload escalation = execute(coach, "{\"query\":\"escalation SLA\"}");

        assertEquals("F020", discount.results().get(0).faqId());
        assertEquals("F021", escalation.results().get(0).faqId());
    }

    @Test
    void aQueryForPaymentsFindsThePaymentMethodsEntry() {
        FaqResultsPayload payload = execute(new Caller("P001", Role.PARENT), "{\"query\":\"payments\"}");

        assertEquals("F014", payload.results().get(0).faqId());
    }

    @Test
    void aQueryWithNoMatchingEntryReturnsNoResults() {
        FaqResultsPayload payload = execute(new Caller("ST001", Role.TEEN),
                "{\"query\":\"banana zzzz\"}");

        assertTrue(payload.results().isEmpty());
    }

    @Test
    void aQueryWithoutAnySearchableWordAsksForClarification() {
        ToolException error = errorFor(() -> execute(new Caller("ST001", Role.TEEN),
                "{\"query\":\"what is\"}"));

        assertEquals(ErrorCode.NEEDS_CLARIFICATION, error.code());
    }

    @Test
    void missingBlankOrNonStringQueriesAreInvalidRequests() {
        Caller teen = new Caller("ST001", Role.TEEN);

        assertEquals(ErrorCode.INVALID_REQUEST, errorFor(() -> execute(teen, "{}")).code());
        assertEquals(ErrorCode.INVALID_REQUEST, errorFor(() -> execute(teen, "{\"query\":\"  \"}")).code());
        assertEquals(ErrorCode.INVALID_REQUEST, errorFor(() -> execute(teen, "{\"query\":7}")).code());
        assertEquals(ErrorCode.INVALID_REQUEST, errorFor(() -> execute(teen,
                "{\"query\":\"refund\",\"student_id\":\"ST001\"}")).code());
    }

    @Test
    void anUnknownCallerOrWrongRoleIsForbidden() {
        // An invented coach id must not be treated as staff: that is who can see internal FAQs.
        assertEquals(ErrorCode.FORBIDDEN, errorFor(() -> execute(new Caller("C99", Role.COACH),
                "{\"query\":\"retention discount\"}")).code());
        assertEquals(ErrorCode.FORBIDDEN, errorFor(() -> execute(new Caller("ST001", Role.COACH),
                "{\"query\":\"retention discount\"}")).code());
        assertEquals(ErrorCode.FORBIDDEN, errorFor(() -> execute(new Caller("P999", Role.PARENT),
                "{\"query\":\"refund\"}")).code());
    }

    @Test
    void theViewNeverExposesAudienceOrCategory() {
        String json = jsonMapper.writeValueAsString(execute(new Caller("C01", Role.COACH),
                "{\"query\":\"retention discount\"}"));

        assertFalse(json.contains("\"audience\""));
        assertFalse(json.contains("\"category\""));
        assertTrue(json.contains("\"faq_id\":\"F020\""));
    }

    private FaqResultsPayload execute(Caller caller, String argsJson) {
        return (FaqResultsPayload) tool.execute(caller, TestData.args(argsJson));
    }

    private static ToolException errorFor(Executable action) {
        return assertThrows(ToolException.class, action);
    }
}
