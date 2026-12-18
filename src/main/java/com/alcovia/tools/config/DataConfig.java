package com.alcovia.tools.config;

import com.alcovia.tools.dataset.DatasetLoader;
import com.alcovia.tools.dataset.SourceDataset;
import com.alcovia.tools.service.ReferenceClock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Wires the read-only source snapshot and the assignment clock.
 *
 * <p>The snapshot is loaded once at startup, so a missing or broken dataset stops the
 * application immediately instead of failing later inside a tool call.</p>
 */
@Configuration
public class DataConfig {

    @Bean
    public SourceDataset sourceDataset(DatasetLoader loader) {
        return loader.load();
    }

    @Bean
    public ReferenceClock referenceClock(SourceDataset sourceDataset) {
        return new ReferenceClock(sourceDataset.meta());
    }
}
