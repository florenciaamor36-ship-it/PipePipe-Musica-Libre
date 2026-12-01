package com.zapia.pipemusic;

import com.grack.nanojson.JsonArray;
import com.grack.nanojson.JsonObject;
import com.grack.nanojson.JsonParser;
import com.grack.nanojson.JsonParserException;
import org.schabi.newpipe.extractor.InfoItem;
import org.schabi.newpipe.extractor.Page;
import org.schabi.newpipe.extractor.StreamingService;
import org.schabi.newpipe.extractor.exceptions.ExtractionException;
import org.schabi.newpipe.extractor.exceptions.ParsingException;
import org.schabi.newpipe.extractor.linkhandler.SearchQueryHandler;
import org.schabi.newpipe.extractor.search.SearchExtractor;
import org.schabi.newpipe.extractor.stream.StreamInfoItem;
import org.schabi.newpipe.extractor.stream.StreamType;

import java.io.IOException;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Internet Archive search constrained to netlabel music with an explicit open license. */
public final class InternetArchiveSearchExtractor extends SearchExtractor {
    private static final int ARCHIVE_ROWS = 6;
    private static final int MAX_TRACKS_PER_PAGE = 36;
    private static final String MUSIC_SUBJECT_QUERY = "(subject:electronic OR subject:ambient OR subject:techno "
            + "OR subject:house OR subject:music OR subject:rock OR subject:jazz OR subject:hip-hop "
            + "OR subject:classical OR subject:experimental OR subject:drum-and-bass OR subject:metal)";
    private static final String LICENSE_QUERY = "(licenseurl:\"http://creativecommons.org/licenses/by/4.0/\" "
            + "OR licenseurl:\"https://creativecommons.org/licenses/by/4.0/\" "
            + "OR licenseurl:\"http://creativecommons.org/licenses/by-sa/4.0/\" "
            + "OR licenseurl:\"https://creativecommons.org/licenses/by-sa/4.0/\" "
            + "OR licenseurl:\"http://creativecommons.org/licenses/by/3.0/\" "
            + "OR licenseurl:\"https://creativecommons.org/licenses/by/3.0/\" "
            + "OR licenseurl:\"http://creativecommons.org/licenses/by-sa/3.0/\" "
            + "OR licenseurl:\"https://creativecommons.org/licenses/by-sa/3.0/\" "
            + "OR licenseurl:\"http://creativecommons.org/publicdomain/zero/1.0/\" "
            + "OR licenseurl:\"https://creativecommons.org/publicdomain/zero/1.0/\")";

    public InternetArchiveSearchExtractor(final StreamingService service, final SearchQueryHandler handler) {
        super(service, handler);
    }

    static String searchUrl(final String query, final int page) {
        final String cleanQuery = query == null ? "" : query.trim();
        final String archiveQuery = "collection:netlabels AND mediatype:audio AND " + MUSIC_SUBJECT_QUERY
                + " AND " + LICENSE_QUERY
                + (cleanQuery.isEmpty() ? "" : " AND (title:\"" + escapeLucene(cleanQuery)
                + "\" OR creator:\"" + escapeLucene(cleanQuery) + "\")");
        return "https://archive.org/advancedsearch.php?q=" + enc(archiveQuery)
                + "&fl%5B%5D=identifier&fl%5B%5D=title&fl%5B%5D=creator&fl%5B%5D=licenseurl"
                + "&rows=" + ARCHIVE_ROWS + "&page=" + page + "&output=json&sort%5B%5D=downloads%20desc";
    }

    private static String escapeLucene(final String value) {
        return value.replace("\\", " ").replace("\"", " ").replace("\n", " ");
    }

    private static String enc(final String value) {
        try {
            return URLEncoder.encode(value, "UTF-8");
        } catch (final java.io.UnsupportedEncodingException impossible) {
            throw new IllegalStateException("UTF-8 is required by the Java platform", impossible);
        }
    }

    @Override public void onFetchPage(final org.schabi.newpipe.extractor.downloader.Downloader downloader) { }

    @Override protected InfoItemsPage<InfoItem> getInitialPageInternal() throws IOException, ExtractionException {
        return loadPage(searchUrl(getSearchString(), 1), 1);
    }

    @Override protected InfoItemsPage<InfoItem> getPageInternal(final Page page) throws IOException, ExtractionException {
        final int pageNumber;
        try {
            pageNumber = Integer.parseInt(page.getId());
        } catch (final Exception ignored) {
            throw new ExtractionException("Invalid Internet Archive page number");
        }
        return loadPage(searchUrl(getSearchString(), pageNumber), pageNumber);
    }

    private InfoItemsPage<InfoItem> loadPage(final String url, final int pageNumber)
            throws IOException, ExtractionException {
        final List<InfoItem> tracks = new ArrayList<>();
        final long total;
        try {
            final JsonObject response = JsonParser.object().from(getDownloader().get(url).responseBody())
                    .getObject("response");
            if (response == null) throw new ExtractionException("Internet Archive returned no search response");
            total = response.getLong("numFound", 0L);
            final JsonArray records = response.getArray("docs");
            if (records != null) {
                for (int i = 0; i < records.size() && tracks.size() < MAX_TRACKS_PER_PAGE; i++) {
                    final JsonObject record = records.getObject(i);
                    final String identifier = record.getString("identifier", "");
                    if (identifier.isEmpty()) continue;
                    final JsonObject metadata = readMetadata(identifier);
                    if (!isAllowed(metadata)) continue;
                    final JsonArray files = metadata.getArray("files");
                    if (files == null) continue;
                    for (int f = 0; f < files.size() && tracks.size() < MAX_TRACKS_PER_PAGE; f++) {
                        final JsonObject file = files.getObject(f);
                        final String filename = file.getString("name", "");
                        if (!isPlayableMp3(file, filename)) continue;
                        tracks.add(toItem(identifier, record, metadata, file, filename));
                    }
                }
            }
        } catch (final JsonParserException | NullPointerException ex) {
            throw new ExtractionException("Could not read Internet Archive search results", ex);
        }

        final Page next = (pageNumber * ARCHIVE_ROWS < total)
                ? new Page("https://archive.org/advancedsearch.php", String.valueOf(pageNumber + 1)) : null;
        return new InfoItemsPage<>(tracks, next, Collections.emptyList());
    }

    private JsonObject readMetadata(final String identifier) throws IOException, ExtractionException {
        try {
            return JsonParser.object().from(getDownloader().get(
                    "https://archive.org/metadata/" + InternetArchiveService.encodePathSegment(identifier))
                    .responseBody());
        } catch (final JsonParserException ex) {
            throw new ExtractionException("Could not read Internet Archive item metadata", ex);
        }
    }

    private StreamInfoItem toItem(final String identifier, final JsonObject record,
                                  final JsonObject root, final JsonObject file,
                                  final String filename) {
        final JsonObject metadata = root.getObject("metadata");
        final String title = file.getString("title", displayFilename(filename));
        final String artist = file.getString("artist", metadata == null ? "" : metadata.getString("creator", ""));
        final String license = metadata == null ? "" : metadata.getString("licenseurl", "");
        final String itemUrl = "https://archive.org/details/" + InternetArchiveService.encodePathSegment(identifier)
                + "?file=" + InternetArchiveService.encodeQuery(filename);
        final StreamInfoItem item = new StreamInfoItem(getServiceId(), itemUrl, title, StreamType.AUDIO_STREAM);
        item.setUploaderName(artist);
        item.setUploaderUrl("https://archive.org/details/" + InternetArchiveService.encodePathSegment(identifier));
        item.setThumbnailUrl("https://archive.org/services/img/" + InternetArchiveService.encodePathSegment(identifier));
        item.setDuration(parseSeconds(file.getString("length", "0")));
        item.setShortDescription("Internet Archive · " + licenseLabel(license) + " · "
                + record.getString("title", ""));
        return item;
    }

    static boolean isAllowed(final JsonObject root) {
        if (root == null) return false;
        final JsonObject metadata = root.getObject("metadata");
        if (metadata == null || !"audio".equalsIgnoreCase(metadata.getString("mediatype", ""))) return false;
        final JsonArray collections = metadata.getArray("collection");
        boolean fromNetlabels = false;
        if (collections != null) {
            for (int i = 0; i < collections.size(); i++) {
                if ("netlabels".equalsIgnoreCase(collections.getString(i))) {
                    fromNetlabels = true;
                    break;
                }
            }
        }
        if (!fromNetlabels) return false;
        final String license = metadata.getString("licenseurl", "").trim().toLowerCase();
        return license.equals("http://creativecommons.org/licenses/by/4.0/")
                || license.equals("https://creativecommons.org/licenses/by/4.0/")
                || license.equals("http://creativecommons.org/licenses/by-sa/4.0/")
                || license.equals("https://creativecommons.org/licenses/by-sa/4.0/")
                || license.equals("http://creativecommons.org/licenses/by/3.0/")
                || license.equals("https://creativecommons.org/licenses/by/3.0/")
                || license.equals("http://creativecommons.org/licenses/by-sa/3.0/")
                || license.equals("https://creativecommons.org/licenses/by-sa/3.0/")
                || license.equals("http://creativecommons.org/publicdomain/zero/1.0/")
                || license.equals("https://creativecommons.org/publicdomain/zero/1.0/");
    }

    static boolean isPlayableMp3(final JsonObject file, final String filename) {
        if (filename.isEmpty() || filename.contains("/")) return false;
        final String format = file.getString("format", "").toLowerCase();
        return filename.toLowerCase().endsWith(".mp3")
                && (format.contains("mp3") || format.contains("mpeg"));
    }

    private static long parseSeconds(final String value) {
        try {
            if (value.contains(":")) {
                long seconds = 0L;
                for (final String part : value.split(":")) {
                    seconds = seconds * 60L + Long.parseLong(part.trim());
                }
                return seconds;
            }
            return Math.round(Double.parseDouble(value));
        } catch (final Exception ignored) { return 0L; }
    }

    static String displayFilename(final String filename) {
        final int dot = filename.lastIndexOf('.');
        return (dot > 0 ? filename.substring(0, dot) : filename).replace('_', ' ');
    }

    static String licenseLabel(final String license) {
        if (license.toLowerCase().contains("publicdomain/zero")) return "CC0";
        if (license.contains("by-sa")) return "Creative Commons BY-SA";
        if (license.contains("by/")) return "Creative Commons BY";
        return "Licencia no identificada";
    }
}
