package com.alcovia.tools.tool.impl;

import com.alcovia.tools.auth.AuthorizationService;
import com.alcovia.tools.dto.args.GetRoadmapArgs;
import com.alcovia.tools.dto.response.RoadmapPayload;
import com.alcovia.tools.error.ToolException;
import com.alcovia.tools.model.Caller;
import com.alcovia.tools.model.Roadmap;
import com.alcovia.tools.service.DataStore;
import com.alcovia.tools.tool.Tool;
import com.alcovia.tools.tool.ToolArgs;
import com.alcovia.tools.tool.schema.ToolSchema;
import com.alcovia.tools.tool.schema.ToolSchemaBuilder;
import org.springframework.stereotype.Component;

import java.util.Objects;

/**
 * {@code get_roadmap}: one student's goals and milestones.
 *
 * <p>Access is checked before the roadmap is looked up, so a caller who is not related to the
 * student is refused rather than told whether the roadmap exists. A related caller whose student
 * has no roadmap (one of the newer students) gets {@code not_found}: the data does not support
 * an answer, and an empty roadmap would read as "no goals yet".</p>
 */
@Component
public class GetRoadmapTool implements Tool {

    public static final String NAME = "get_roadmap";

    private final DataStore dataStore;
    private final AuthorizationService authorization;

    public GetRoadmapTool(DataStore dataStore, AuthorizationService authorization) {
        this.dataStore = Objects.requireNonNull(dataStore, "dataStore");
        this.authorization = Objects.requireNonNull(authorization, "authorization");
    }

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public String description() {
        return "Returns one student's roadmap: their goals and milestones with their status. "
                + "Use it to answer what the student is working on or what is left. Requires "
                + "student_id; a caller who is not authorised for that student gets forbidden, "
                + "and a student with no roadmap on record gets not_found rather than an empty "
                + "roadmap. Read-only: it changes nothing.";
    }

    @Override
    public ToolSchema schema() {
        return ToolSchemaBuilder.object()
                .requiredString("student_id",
                        "ID of the student whose roadmap is wanted, for example ST001. Must be a "
                                + "student the caller is authorised for.")
                .build();
    }

    @Override
    public Object execute(Caller caller, ToolArgs args) {
        args.requireOnly("student_id");
        GetRoadmapArgs typedArgs = new GetRoadmapArgs(args.requireString("student_id"));
        String studentId = typedArgs.studentId();

        authorization.requireStudentAccess(caller, studentId);

        Roadmap roadmap = dataStore.findRoadmap(studentId)
                .orElseThrow(() -> ToolException.notFound(
                        "No roadmap is on record for student " + studentId));

        return RoadmapPayload.from(roadmap);
    }
}
