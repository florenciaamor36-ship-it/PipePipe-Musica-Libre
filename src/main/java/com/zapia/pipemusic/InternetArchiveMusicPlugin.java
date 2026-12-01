package com.zapia.pipemusic;

import org.schabi.newpipe.extractor.StreamingService;
import org.schabi.newpipe.extractor.plugin.PipePipePlugin;
import org.schabi.newpipe.extractor.plugin.PluginContext;

import javax.annotation.Nonnull;

/** PipePipe entry point for the Internet Archive open-music service. */
public final class InternetArchiveMusicPlugin implements PipePipePlugin {
    @Nonnull
    @Override
    public StreamingService createService(final int serviceId, @Nonnull final PluginContext context) {
        return new InternetArchiveService(serviceId, context.getPreferences());
    }
}
