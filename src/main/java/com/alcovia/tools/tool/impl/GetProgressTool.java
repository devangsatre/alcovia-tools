package com.alcovia.tools.tool.impl;

import com.alcovia.tools.auth.AuthorizationService;
import com.alcovia.tools.dto.args.GetProgressArgs;
import com.alcovia.tools.dto.response.ProgressPayload;
import com.alcovia.tools.dto.view.ProgressEntryView;
import com.alcovia.tools.error.ToolException;
import com.alcovia.tools.model.Caller;
import com.alcovia.tools.model.ProgressLog;
import com.alcovia.tools.service.DataStore;
import com.alcovia.tools.service.ReferenceClock;
import com.alcovia.tools.tool.Tool;
import com.alcovia.tools.tool.ToolArgs;
import com.alcovia.tools.tool.ToolDates;
import com.alcovia.tools.tool.schema.ToolSchema;
import com.alcovia.tools.tool.schema.ToolSchemaBuilder;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * {@code get_progress}: a student's progress log entries in an inclusive date range.
 *
 * <p>The source rows are untidy in two ways and both are handled here: dates appear as ISO
 * ({@code 2026-12-07}) and as {@code dd/MM/yyyy} ({@code 17/12/2026}), and one row stores the
 * student id in lower case ({@code st003}). Rows are therefore matched on the student id ignoring
 * case, compared on parsed {@link LocalDate} values, and returned with an ISO date and the
 * canonical student id. The range is inclusive; an absent {@code to} means "up to the reference
 * date" from meta.json, not the machine clock.</p>
 */
@Component
public class GetProgressTool implements Tool {

    public static final String NAME = "get_progress";

    private static final Comparator<DatedLog> BY_DATE =
            Comparator.comparing((DatedLog log) -> log.date(), Comparator.nullsLast(Comparator.naturalOrder()))
                    .thenComparing(log -> log.log().logId());

    private final DataStore dataStore;
    private final AuthorizationService authorization;
    private final ReferenceClock clock;

    public GetProgressTool(
            DataStore dataStore,
            AuthorizationService authorization,
            ReferenceClock clock) {
        this.dataStore = Objects.requireNonNull(dataStore, "dataStore");
        this.authorization = Objects.requireNonNull(authorization, "authorization");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public String description() {
        return "Returns a student's dated progress log entries, oldest first, each with its ISO "
                + "date and text. Use it to review how a student has been progressing. Requires "
                + "student_id; the optional inclusive ISO dates 'from' and 'to' bound the range "
                + "('to' defaults to the current reference date, and 'from' after 'to' is an "
                + "invalid_request). Read-only: it changes nothing.";
    }

    @Override
    public ToolSchema schema() {
        return ToolSchemaBuilder.object()
                .requiredString("student_id",
                        "ID of the student whose progress is wanted, for example ST001. Must be a "
                                + "student the caller is authorised for.")
                .optionalDate("from",
                        "Optional inclusive start of the date range as an ISO date (yyyy-MM-dd). "
                                + "Omit it to start from the earliest entry.")
                .optionalDate("to",
                        "Optional inclusive end of the date range as an ISO date (yyyy-MM-dd). "
                                + "Omit it to stop at the current reference date.")
                .build();
    }

    @Override
    public Object execute(Caller caller, ToolArgs args) {
        args.requireOnly("student_id", "from", "to");
        GetProgressArgs typedArgs = new GetProgressArgs(
                args.requireString("student_id"),
                args.optionalNonBlank("from"),
                args.optionalNonBlank("to"));

        LocalDate from = ToolDates.parseArgumentDate(typedArgs.from(), "from");
        LocalDate to = ToolDates.parseArgumentDate(typedArgs.to(), "to");
        if (from != null && to != null && from.isAfter(to)) {
            throw ToolException.invalidRequest("Argument 'from' must not be after 'to'");
        }
        LocalDate upperBound = to != null ? to : clock.today();

        String studentId = typedArgs.studentId();
        authorization.requireStudentAccess(caller, studentId);

        List<ProgressEntryView> entries = dataStore.progressLogs().stream()
                .filter(log -> sameStudent(log, studentId))
                .map(log -> new DatedLog(log, ToolDates.parseLogDate(log.date())))
                .filter(dated -> inRange(dated.date(), from, upperBound))
                .sorted(BY_DATE)
                .map(dated -> toView(dated, studentId))
                .toList();

        return new ProgressPayload(entries);
    }

    private static boolean sameStudent(ProgressLog log, String studentId) {
        return log.studentId() != null && studentId.equalsIgnoreCase(log.studentId().trim());
    }

    private static boolean inRange(LocalDate date, LocalDate from, LocalDate upperBound) {
        if (date == null) {
            return false;
        }
        boolean notBeforeFrom = from == null || !date.isBefore(from);
        boolean notAfterTo = upperBound == null || !date.isAfter(upperBound);
        return notBeforeFrom && notAfterTo;
    }

    private static ProgressEntryView toView(DatedLog dated, String studentId) {
        ProgressLog log = dated.log();
        String date = dated.date() != null ? ToolDates.iso(dated.date()) : log.date();
        return new ProgressEntryView(log.logId(), studentId, date, log.text());
    }

    /** A progress row with its date already parsed, so comparisons are never string comparisons. */
    private record DatedLog(ProgressLog log, Optional<LocalDate> parsedDate) {

        DatedLog {
            Objects.requireNonNull(log, "log");
            Objects.requireNonNull(parsedDate, "parsedDate");
        }

        LocalDate date() {
            return parsedDate.orElse(null);
        }
    }
}
