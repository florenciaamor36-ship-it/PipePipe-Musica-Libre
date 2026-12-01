package com.zapia.pipemusic;

import com.grack.nanojson.JsonArray;
import com.grack.nanojson.JsonObject;
import com.grack.nanojson.JsonParser;
import com.grack.nanojson.JsonParserException;
import org.schabi.newpipe.extractor.MediaFormat;
import org.schabi.newpipe.extractor.StreamingService;
import org.schabi.newpipe.extractor.exceptions.ExtractionException;
import org.schabi.newpipe.extractor.linkhandler.LinkHandler;
import org.schabi.newpipe.extractor.stream.AudioStream;
import org.schabi.newpipe.extractor.stream.DeliveryMethod;
import org.schabi.newpipe.extractor.stream.Description;
import org.schabi.newpipe.extractor.stream.StreamExtractor;
import org.schabi.newpipe.extractor.stream.StreamType;
import org.schabi.newpipe.extractor.stream.VideoStream;

import java.io.IOException;
import java.util.Collections;
import java.util.List;

/** Resolves one openly licensed MP3 file from an Internet Archive item. */
public final class InternetArchiveStreamExtractor extends StreamExtractor {
    private final String identifier;
    private final String filename;
    private JsonObject root;
    private JsonObject metadata;
    private JsonObject audioFile;

    public InternetArchiveStreamExtractor(final StreamingService service, final LinkHandler handler) {
        super(service, handler);
        final String[] parts = handler.getId().split("::", 2);
        identifier = parts.length > 0 ? parts[0] : "";
        filename = parts.length > 1 ? parts[1] : "";
    }

    @Override
    public void onFetchPage(final org.schabi.newpipe.extractor.downloader.Downloader downloader)
            throws IOException, ExtractionException {
        if (identifier.isEmpty() || filename.isEmpty()) {
            throw new ExtractionException("Invalid Internet Archive track address");
        }
        try {
            root = JsonParser.object().from(downloader.get("https://archive.org/metadata/"
                    + InternetArchiveService.encodePathSegment(identifier)).responseBody());
            metadata = root.getObject("metadata");
            if (!InternetArchiveSearchExtractor.isAllowed(root)) {
                throw new ExtractionException("This item does not declare one of the supported open licenses");
            }
            final JsonArray files = root.getArray("files");
            if (files != null) {
                for (int i = 0; i < files.size(); i++) {
                    final JsonObject candidate = files.getObject(i);
                    if (filename.equals(candidate.getString("name", ""))
                            && InternetArchiveSearchExtractor.isPlayableMp3(candidate, filename)) {
                        audioFile = candidate;
                        break;
                    }
                }
            }
            if (audioFile == null) {
                throw new ExtractionException("The selected audio file is not available");
            }
        } catch (final JsonParserException ex) {
            throw new ExtractionException("Could not parse Internet Archive metadata", ex);
        }
    }

    @Override public String getName() {
        return audioFile == null ? InternetArchiveSearchExtractor.displayFilename(filename)
                : audioFile.getString("title", InternetArchiveSearchExtractor.displayFilename(filename));
    }

    @Override public String getThumbnailUrl() {
        return "https://archive.org/services/img/" + InternetArchiveService.encodePathSegment(identifier);
    }

    @Override public String getUploaderName() {
        return audioFile == null ? "" : audioFile.getString("artist",
                metadata == null ? "" : metadata.getString("creator", ""));
    }

    @Override public String getUploaderUrl() {
        return "https://archive.org/details/" + InternetArchiveService.encodePathSegment(identifier);
    }

    @Override public long getLength() {
        return audioFile == null ? 0L
                : Math.round(parseDouble(audioFile.getString("length", "0")));
    }

    @Override public Description getDescription() {
        final String text = metadata == null ? "" : metadata.getString("description", "");
        final String license = metadata == null ? "" : metadata.getString("licenseurl", "");
        final String rights = "Licencia declarada por Internet Archive: "
                + InternetArchiveSearchExtractor.licenseLabel(license) + " (" + license + ").\n\n"
                + "Verificá las condiciones del registro original antes de reutilizar o redistribuir el audio.";
        return new Description((text.isEmpty() ? "" : text + "\n\n") + rights, Description.PLAIN_TEXT);
    }

    @Override public List<AudioStream> getAudioStreams() throws IOException, ExtractionException {
        assertPageFetched();
        if (audioFile == null) return Collections.emptyList();
        final String url = "https://archive.org/download/" + InternetArchiveService.encodePathSegment(identifier)
                + "/" + InternetArchiveService.encodePathSegment(filename);
        final AudioStream stream = new AudioStream.Builder()
                .setId("ia-mp3")
                .setContent(url, true)
                .setMediaFormat(MediaFormat.MP3)
                .setDeliveryMethod(DeliveryMethod.PROGRESSIVE_HTTP)
                .setAverageBitrate(AudioStream.UNKNOWN_BITRATE)
                .build();
        return Collections.singletonList(stream);
    }

    @Override public List<VideoStream> getVideoStreams() { return Collections.emptyList(); }
    @Override public List<VideoStream> getVideoOnlyStreams() { return Collections.emptyList(); }
    @Override public StreamType getStreamType() { return StreamType.AUDIO_STREAM; }

    private static double parseDouble(final String value) {
        try {
            if (value.contains(":")) {
                double seconds = 0.0;
                for (final String part : value.split(":")) {
                    seconds = seconds * 60.0 + Double.parseDouble(part.trim());
                }
                return seconds;
            }
            return Double.parseDouble(value);
        } catch (final Exception ignored) { return 0.0; }
    }
}
