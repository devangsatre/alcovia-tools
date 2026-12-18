package com.alcovia.tools.tool.impl;

import com.alcovia.tools.auth.AuthorizationService;
import com.alcovia.tools.auth.FaqVisibility;
import com.alcovia.tools.dto.args.SearchFaqsArgs;
import com.alcovia.tools.dto.response.FaqResultsPayload;
import com.alcovia.tools.dto.view.FaqView;
import com.alcovia.tools.error.ToolException;
import com.alcovia.tools.model.Caller;
import com.alcovia.tools.model.FaqEntry;
import com.alcovia.tools.service.DataStore;
import com.alcovia.tools.tool.FaqConflicts;
import com.alcovia.tools.tool.FaqSearch;
import com.alcovia.tools.tool.Tool;
import com.alcovia.tools.tool.ToolArgs;
import com.alcovia.tools.tool.schema.ToolSchema;
import com.alcovia.tools.tool.schema.ToolSchemaBuilder;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Objects;

/**
 * {@code search_faqs}: FAQ entries that answer the caller's question.
 *
 * <p>Three rules apply before any entry can be returned, in this order: the caller must be a
 * known person, only entries their role may see are considered (internal entries are coach-only),
 * and when two entries answer the same question only the most recently updated one is kept. The
 * remaining entries are ranked by {@link FaqSearch}; a query with nothing searchable in it asks
 * for clarification, and a query nothing matches returns an empty list rather than a near miss.</p>
 */
@Component
public class SearchFaqsTool implements Tool {

    public static final String NAME = "search_faqs";

    private final DataStore dataStore;
    private final AuthorizationService authorization;

    public SearchFaqsTool(DataStore dataStore, AuthorizationService authorization) {
        this.dataStore = Objects.requireNonNull(dataStore, "dataStore");
        this.authorization = Objects.requireNonNull(authorization, "authorization");
    }

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public String description() {
        return "Searches Alcovia's programme FAQs and returns the entries that answer the caller's "
                + "question, keeping only the newest entry when two answer the same question. Use "
                + "it for general questions about the programme, policies or how things work, not "
                + "for a student's own data. Requires a free-text query; a query with nothing "
                + "searchable answers needs_clarification, and a query nothing matches returns an "
                + "empty list. Internal entries are visible to coaches only. Read-only.";
    }

    @Override
    public ToolSchema schema() {
        return ToolSchemaBuilder.object()
                .requiredString("query",
                        "The caller's question in free text, for example 'how do refunds work?'. "
                                + "Must contain at least one searchable word.")
                .build();
    }

    @Override
    public Object execute(Caller caller, ToolArgs args) {
        args.requireOnly("query");
        SearchFaqsArgs typedArgs = new SearchFaqsArgs(args.requireString("query"));

        authorization.requireKnownCaller(caller);
        if (!FaqSearch.hasSearchableWords(typedArgs.query())) {
            throw ToolException.needsClarification(
                    "The query has no searchable words. Ask a specific question about Alcovia.");
        }

        List<FaqEntry> visible = FaqVisibility.visibleOnly(dataStore.faqs(), caller);
        List<FaqEntry> current = FaqConflicts.latestPerQuestion(visible);
        List<FaqView> results = FaqSearch.search(current, typedArgs.query()).stream()
                .map(FaqView::from)
                .toList();

        return new FaqResultsPayload(results);
    }
}
