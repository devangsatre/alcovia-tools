package com.alcovia.tools.auth;

import com.alcovia.tools.error.ErrorCode;
import com.alcovia.tools.error.ToolException;
import com.alcovia.tools.model.Caller;
import com.alcovia.tools.model.Role;
import com.alcovia.tools.model.Session;
import com.alcovia.tools.service.DataStore;
import com.alcovia.tools.state.RuntimeStateManager;
import com.alcovia.tools.support.TestData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AuthorizationServiceTest {

    private DataStore dataStore;
    private AuthorizationService authorization;

    @BeforeEach
    void setUp() {
        dataStore = TestData.dataStore(new RuntimeStateManager());
        authorization = new AuthorizationService(dataStore);
    }

    @Test
    void aTeenMayAccessOnlyTheirOwnStudent() {
        Caller teen = new Caller("ST001", Role.TEEN);

        assertTrue(authorization.canAccessStudent(teen, "ST001"));
        assertFalse(authorization.canAccessStudent(teen, "ST002"));
        assertDoesNotThrow(() -> authorization.requireStudentAccess(teen, "ST001"));
        assertEquals(ErrorCode.FORBIDDEN,
                errorFor(() -> authorization.requireStudentAccess(teen, "ST002")).code());
    }

    @Test
    void aParentMayAccessEveryChildLinkedThroughTheData() {
        Caller parent = new Caller("P004", Role.PARENT);

        assertEquals(Set.of("ST005", "ST006"), authorization.accessibleStudentIds(parent));
        assertDoesNotThrow(() -> authorization.requireStudentAccess(parent, "ST005"));
        assertDoesNotThrow(() -> authorization.requireStudentAccess(parent, "ST006"));
        assertEquals(ErrorCode.FORBIDDEN,
                errorFor(() -> authorization.requireStudentAccess(parent, "ST001")).code());
    }

    @Test
    void bothParentsOfTheSameStudentAreLinked() {
        Caller firstParent = new Caller("P006", Role.PARENT);
        Caller secondParent = new Caller("P007", Role.PARENT);

        assertTrue(authorization.canAccessStudent(firstParent, "ST008"));
        assertTrue(authorization.canAccessStudent(secondParent, "ST008"));
    }

    @Test
    void aCoachMayAccessOnlyTheirOwnStudents() {
        Caller coach = new Caller("C01", Role.COACH);

        assertEquals(Set.of("ST001", "ST002", "ST005", "ST008", "ST012"),
                authorization.accessibleStudentIds(coach));
        assertDoesNotThrow(() -> authorization.requireStudentAccess(coach, "ST002"));
        assertEquals(ErrorCode.FORBIDDEN,
                errorFor(() -> authorization.requireStudentAccess(coach, "ST004")).code());
    }

    @Test
    void anUnknownStudentIsNotFoundRatherThanForbidden() {
        Caller teen = new Caller("ST001", Role.TEEN);

        assertEquals(ErrorCode.NOT_FOUND,
                errorFor(() -> authorization.requireStudentAccess(teen, "ST999")).code());
    }

    @Test
    void aMissingStudentIdIsAnInvalidRequest() {
        Caller teen = new Caller("ST001", Role.TEEN);

        assertEquals(ErrorCode.INVALID_REQUEST,
                errorFor(() -> authorization.requireStudentAccess(teen, "  ")).code());
    }

    @Test
    void theShapeOfAnIdNeverGrantsAccess() {
        Caller parentIdClaimedAsTeen = new Caller("P004", Role.TEEN);
        Caller unknownId = new Caller("P999", Role.PARENT);
        Caller unidentified = new Caller(" ", Role.TEEN);

        assertEquals(ErrorCode.FORBIDDEN,
                errorFor(() -> authorization.requireStudentAccess(parentIdClaimedAsTeen, "ST005")).code());
        assertEquals(ErrorCode.FORBIDDEN,
                errorFor(() -> authorization.requireStudentAccess(unknownId, "ST005")).code());
        assertEquals(ErrorCode.FORBIDDEN,
                errorFor(() -> authorization.requireStudentAccess(unidentified, "ST005")).code());
        assertEquals(ErrorCode.FORBIDDEN,
                errorFor(() -> authorization.requireStudentAccess(null, "ST005")).code());
    }

    @Test
    void sessionAccessFollowsTheStudentTheSessionBelongsTo() {
        Session session = dataStore.findSession("S001").orElseThrow();
        assertEquals("ST001", session.studentId());

        assertDoesNotThrow(() -> authorization.requireSessionAccess(new Caller("P001", Role.PARENT), session));
        assertEquals(ErrorCode.FORBIDDEN,
                errorFor(() -> authorization.requireSessionAccess(new Caller("P002", Role.PARENT), session)).code());
    }

    @Test
    void aSessionRefusalNamesTheSessionButNotTheStudentItBelongsTo() {
        // S005 belongs to ST014. P001 never supplied a student id, so the refusal must not
        // hand one over.
        Session session = dataStore.findSession("S005").orElseThrow();
        assertEquals("ST014", session.studentId());

        ToolException error = errorFor(
                () -> authorization.requireSessionAccess(new Caller("P001", Role.PARENT), session));

        assertEquals(ErrorCode.FORBIDDEN, error.code());
        assertTrue(error.getMessage().contains("S005"));
        assertFalse(error.getMessage().contains("ST014"));
    }

    private static ToolException errorFor(Executable action) {
        return assertThrows(ToolException.class, action);
    }
}
