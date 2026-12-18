package com.alcovia.tools.support;

import com.alcovia.tools.config.JacksonConfig;
import com.alcovia.tools.dataset.DatasetLoader;
import com.alcovia.tools.dataset.SourceDataset;
import com.alcovia.tools.service.DataStore;
import com.alcovia.tools.state.RuntimeStateManager;
import com.alcovia.tools.tool.ToolArgs;
import tools.jackson.databind.json.JsonMapper;

/** Fixtures so every unit test reads the real datasets from the project's {@code data} folder. */
public final class TestData {

    public static final String DATA_DIRECTORY = "data";

    private TestData() {
    }

    public static JsonMapper jsonMapper() {
        return new JacksonConfig().jsonMapper();
    }

    public static SourceDataset sourceDataset() {
        return new DatasetLoader(DATA_DIRECTORY, jsonMapper()).load();
    }

    public static DataStore dataStore(RuntimeStateManager runtimeStates) {
        return new DataStore(sourceDataset(), runtimeStates);
    }

    /** Tool arguments built from a JSON object literal, the way a request would arrive. */
    public static ToolArgs args(String json) {
        JsonMapper mapper = jsonMapper();
        return ToolArgs.read(mapper, mapper.readTree(json));
    }
}
