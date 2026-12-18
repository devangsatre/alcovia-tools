package com.alcovia.tools.tool.impl;

import com.alcovia.tools.auth.AuthorizationService;
import com.alcovia.tools.dto.response.RoadmapPayload;
import com.alcovia.tools.dto.view.GoalView;
import com.alcovia.tools.dto.view.MilestoneView;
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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class GetRoadmapToolTest {

    private DataStore dataStore;
    private GetRoadmapTool tool;

    @BeforeEach
    void setUp() {
        dataStore = TestData.dataStore(new RuntimeStateManager());
        tool = new GetRoadmapTool(dataStore, new AuthorizationService(dataStore));
    }

    @Test
    void aTeenGetsTheirOwnRoadmap() {
        RoadmapPayload payload = execute(new Caller("ST001", Role.TEEN), "{\"student_id\":\"ST001\"}");

        assertEquals("ST001", payload.studentId());
        assertEquals("2026-12-01", payload.updatedAt());
        assertEquals(2, payload.goals().size());
        GoalView firstGoal = payload.goals().get(0);
        assertEquals("ST001-G1", firstGoal.goalId());
        assertEquals("Career exploration", firstGoal.title());
        assertEquals(4, firstGoal.milestones().size());
        assertEquals(new MilestoneView("ST001-G1-M1", "Shortlist three career paths", "done", "2026-10-24"),
                firstGoal.milestones().get(0));
        assertEquals(new MilestoneView("ST001-G1-M4", "Shadow a professional for a day", "not_started", "2027-03-17"),
                firstGoal.milestones().get(3));
        assertEquals(RoadmapPayload.from(dataStore.findRoadmap("ST001").orElseThrow()), payload);
    }

    @Test
    void aParentAndACoachCanReadALinkedStudentsRoadmap() {
        RoadmapPayload asParent = execute(new Caller("P001", Role.PARENT), "{\"student_id\":\"ST001\"}");
        RoadmapPayload asCoach = execute(new Caller("C01", Role.COACH), "{\"student_id\":\"ST012\"}");

        assertEquals("ST001", asParent.studentId());
        assertEquals("ST012", asCoach.studentId());
        assertEquals(2, asCoach.goals().size());
    }

    @Test
    void anotherStudentsRoadmapIsForbidden() {
        assertEquals(ErrorCode.FORBIDDEN, errorFor(
                () -> execute(new Caller("ST001", Role.TEEN), "{\"student_id\":\"ST002\"}")).code());
        assertEquals(ErrorCode.FORBIDDEN, errorFor(
                () -> execute(new Caller("P001", Role.PARENT), "{\"student_id\":\"ST002\"}")).code());
        assertEquals(ErrorCode.FORBIDDEN, errorFor(
                () -> execute(new Caller("C01", Role.COACH), "{\"student_id\":\"ST004\"}")).code());
    }

    @Test
    void anUnknownStudentIsNotFound() {
        assertEquals(ErrorCode.NOT_FOUND, errorFor(
                () -> execute(new Caller("ST001", Role.TEEN), "{\"student_id\":\"ST999\"}")).code());
    }

    @Test
    void aStudentWithoutARoadmapIsNotFoundRatherThanAnEmptyRoadmap() {
        Caller coach = new Caller("C03", Role.COACH);

        assertEquals(ErrorCode.NOT_FOUND,
                errorFor(() -> execute(coach, "{\"student_id\":\"ST015\"}")).code());
    }

    @Test
    void authorizationIsCheckedBeforeTheRoadmapLookup() {
        // ST015 exists but has no roadmap; an unrelated caller must be refused, not told that.
        assertEquals(ErrorCode.FORBIDDEN, errorFor(
                () -> execute(new Caller("P001", Role.PARENT), "{\"student_id\":\"ST015\"}")).code());
        assertEquals(ErrorCode.FORBIDDEN, errorFor(
                () -> execute(new Caller("ST001", Role.TEEN), "{\"student_id\":\"ST015\"}")).code());
    }

    @Test
    void missingBlankOrNonStringStudentIdsAreInvalidRequests() {
        Caller teen = new Caller("ST001", Role.TEEN);

        assertEquals(ErrorCode.INVALID_REQUEST, errorFor(() -> execute(teen, "{}")).code());
        assertEquals(ErrorCode.INVALID_REQUEST, errorFor(() -> execute(teen, "{\"student_id\":\"  \"}")).code());
        assertEquals(ErrorCode.INVALID_REQUEST, errorFor(() -> execute(teen, "{\"student_id\":7}")).code());
    }

    @Test
    void unknownArgumentsAreRejected() {
        Caller teen = new Caller("ST001", Role.TEEN);

        assertEquals(ErrorCode.INVALID_REQUEST, errorFor(
                () -> execute(teen, "{\"student_id\":\"ST001\",\"status\":\"upcoming\"}")).code());
    }

    private RoadmapPayload execute(Caller caller, String argsJson) {
        return (RoadmapPayload) tool.execute(caller, TestData.args(argsJson));
    }

    private static ToolException errorFor(Executable action) {
        return assertThrows(ToolException.class, action);
    }
}
