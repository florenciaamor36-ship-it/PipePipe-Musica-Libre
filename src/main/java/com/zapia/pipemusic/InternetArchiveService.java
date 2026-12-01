package com.zapia.pipemusic;

import org.schabi.newpipe.extractor.StreamingService;
import org.schabi.newpipe.extractor.channel.ChannelExtractor;
import org.schabi.newpipe.extractor.channel.ChannelTabExtractor;
import org.schabi.newpipe.extractor.comments.CommentsExtractor;
import org.schabi.newpipe.extractor.exceptions.ExtractionException;
import org.schabi.newpipe.extractor.kiosk.KioskList;
import org.schabi.newpipe.extractor.linkhandler.LinkHandler;
import org.schabi.newpipe.extractor.linkhandler.LinkHandlerFactory;
import org.schabi.newpipe.extractor.linkhandler.ListLinkHandler;
import org.schabi.newpipe.extractor.linkhandler.ListLinkHandlerFactory;
import org.schabi.newpipe.extractor.linkhandler.SearchQueryHandler;
import org.schabi.newpipe.extractor.linkhandler.SearchQueryHandlerFactory;
import org.schabi.newpipe.extractor.playlist.PlaylistExtractor;
import org.schabi.newpipe.extractor.plugin.PluginPreferences;
import org.schabi.newpipe.extractor.search.SearchExtractor;
import org.schabi.newpipe.extractor.stream.StreamExtractor;
import org.schabi.newpipe.extractor.subscription.SubscriptionExtractor;
import org.schabi.newpipe.extractor.suggestion.SuggestionExtractor;

import java.util.Collections;

import static org.schabi.newpipe.extractor.StreamingService.ServiceInfo.MediaCapability.AUDIO;

/** Search and play openly licensed music hosted by the Internet Archive Netlabels collection. */
public final class InternetArchiveService extends StreamingService {
    public static final String DISPLAY_NAME = "Música Libre IA";
    private final StreamLinks streamLinks = new StreamLinks();
    private final SearchLinks searchLinks = new SearchLinks();

    public InternetArchiveService(final int serviceId, final PluginPreferences ignored) {
        super(serviceId, DISPLAY_NAME, Collections.singletonList(AUDIO));
    }

    @Override public String getBaseUrl() { return "https://archive.org"; }
    @Override public LinkHandlerFactory getStreamLHFactory() { return streamLinks; }
    @Override public ListLinkHandlerFactory getChannelLHFactory() { return null; }
    @Override public ListLinkHandlerFactory getChannelTabLHFactory() { return null; }
    @Override public ListLinkHandlerFactory getPlaylistLHFactory() { return null; }
    @Override public SearchQueryHandlerFactory getSearchQHFactory() { return searchLinks; }
    @Override public ListLinkHandlerFactory getCommentsLHFactory() { return null; }

    @Override
    public SearchExtractor getSearchExtractor(final SearchQueryHandler queryHandler) {
        return new InternetArchiveSearchExtractor(this, queryHandler);
    }

    @Override public SuggestionExtractor getSuggestionExtractor() { return null; }
    @Override public SubscriptionExtractor getSubscriptionExtractor() { return null; }
    @Override public KioskList getKioskList() throws ExtractionException { return new KioskList(this); }
    @Override public ChannelExtractor getChannelExtractor(final ListLinkHandler handler) throws ExtractionException { throw new ExtractionException("Channels are not supported"); }
    @Override public ChannelTabExtractor getChannelTabExtractor(final ListLinkHandler handler) throws ExtractionException { throw new ExtractionException("Channel tabs are not supported"); }
    @Override public PlaylistExtractor getPlaylistExtractor(final ListLinkHandler handler) throws ExtractionException { throw new ExtractionException("Playlists are not supported"); }
    @Override public StreamExtractor getStreamExtractor(final LinkHandler handler) { return new InternetArchiveStreamExtractor(this, handler); }
    @Override public CommentsExtractor getCommentsExtractor(final ListLinkHandler handler) throws ExtractionException { throw new ExtractionException("Comments are not supported"); }

    private static final class StreamLinks extends LinkHandlerFactory {
        @Override public String getId(final String url) throws org.schabi.newpipe.extractor.exceptions.ParsingException {
            try {
                final java.net.URI uri = java.net.URI.create(url);
                final String path = uri.getPath();
                if (path == null || !path.startsWith("/details/")) {
                    throw new IllegalArgumentException("Expected an archive.org/details URL");
                }
                final String identifier = path.substring("/details/".length()).split("/", 2)[0];
                String file = null;
                if (uri.getRawQuery() != null) {
                    for (final String pair : uri.getRawQuery().split("&")) {
                        final String[] kv = pair.split("=", 2);
                        if (kv.length == 2 && "file".equals(kv[0])) {
                            file = java.net.URLDecoder.decode(kv[1], "UTF-8");
                            break;
                        }
                    }
                }
                if (identifier.isEmpty() || file == null || file.isEmpty()) {
                    throw new IllegalArgumentException("Archive track URL is missing its file");
                }
                return identifier + "::" + file;
            } catch (final Exception ex) {
                throw new org.schabi.newpipe.extractor.exceptions.ParsingException("Invalid Internet Archive track URL", ex);
            }
        }

        @Override public String getUrl(final String id) throws org.schabi.newpipe.extractor.exceptions.ParsingException {
            final String[] parts = id.split("::", 2);
            if (parts.length != 2 || parts[0].isEmpty() || parts[1].isEmpty()) {
                throw new org.schabi.newpipe.extractor.exceptions.ParsingException("Invalid Internet Archive track id");
            }
            return "https://archive.org/details/" + encodePathSegment(parts[0]) + "?file=" + encodeQuery(parts[1]);
        }

        @Override public boolean onAcceptUrl(final String url) {
            return url != null && url.startsWith("https://archive.org/details/") && url.contains("file=");
        }
    }

    private static final class SearchLinks extends SearchQueryHandlerFactory {
        @Override public String getUrl(final String query,
                                      final java.util.List<org.schabi.newpipe.extractor.search.filter.FilterItem> contentFilters,
                                      final java.util.List<org.schabi.newpipe.extractor.search.filter.FilterItem> sortFilters) {
            return InternetArchiveSearchExtractor.searchUrl(query, 1);
        }
    }

    static String encodeQuery(final String value) {
        try {
            return java.net.URLEncoder.encode(value, "UTF-8");
        } catch (final java.io.UnsupportedEncodingException impossible) {
            throw new IllegalStateException("UTF-8 is required by the Java platform", impossible);
        }
    }

    static String encodePathSegment(final String value) {
        return encodeQuery(value).replace("+", "%20");
    }
}
