package com.alcovia.tools.tool.impl;

import com.alcovia.tools.auth.AuthorizationService;
import com.alcovia.tools.dto.args.ListStudentsArgs;
import com.alcovia.tools.dto.response.StudentsPayload;
import com.alcovia.tools.dto.view.StudentView;
import com.alcovia.tools.model.Caller;
import com.alcovia.tools.model.Student;
import com.alcovia.tools.service.DataStore;
import com.alcovia.tools.tool.Tool;
import com.alcovia.tools.tool.ToolArgs;
import com.alcovia.tools.tool.schema.ToolSchema;
import com.alcovia.tools.tool.schema.ToolSchemaBuilder;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

/**
 * {@code list_students}: the students the caller can act for, optionally filtered by name.
 *
 * <p>The set of students comes from {@link AuthorizationService#accessibleStudentIds(Caller)},
 * never from the request: a teen sees only themselves, a parent only their children and a coach
 * only their assigned students. The optional {@code name} filter is a case-insensitive substring
 * match on the student's display name and can only narrow that set.</p>
 */
@Component
public class ListStudentsTool implements Tool {

    public static final String NAME = "list_students";

    private final DataStore dataStore;
    private final AuthorizationService authorization;

    public ListStudentsTool(DataStore dataStore, AuthorizationService authorization) {
        this.dataStore = Objects.requireNonNull(dataStore, "dataStore");
        this.authorization = Objects.requireNonNull(authorization, "authorization");
    }

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public String description() {
        return "Lists the students the current caller is allowed to act for: a teen sees only "
                + "themselves, a parent only their own children, and a coach only their assigned "
                + "students. Use it to find a student_id for the other tools, or to answer "
                + "'which students can I see?'. The optional name filters by a case-insensitive "
                + "substring of the display name and can only narrow that list. Read-only.";
    }

    @Override
    public ToolSchema schema() {
        return ToolSchemaBuilder.object()
                .optionalString("name",
                        "Optional name filter: a case-insensitive substring of the student's "
                                + "display name. Omit it to list every student the caller can act for.")
                .build();
    }

    @Override
    public Object execute(Caller caller, ToolArgs args) {
        args.requireOnly("name");
        ListStudentsArgs typedArgs = new ListStudentsArgs(args.optionalNonBlank("name"));
        authorization.requireKnownCaller(caller);

        List<Student> students = authorization.accessibleStudentIds(caller).stream()
                .map(dataStore::findStudent)
                .flatMap(Optional::stream)
                .filter(student -> matchesName(student, typedArgs.name()))
                .sorted(Comparator.comparing(Student::studentId))
                .toList();

        return new StudentsPayload(students.stream().map(StudentView::from).toList());
    }

    private static boolean matchesName(Student student, String nameFilter) {
        if (nameFilter == null) {
            return true;
        }
        return normalise(student.displayName()).contains(normalise(nameFilter));
    }

    private static String normalise(String value) {
        return value == null ? "" : value.trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }
}
