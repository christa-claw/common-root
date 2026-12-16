package org.religioustext.app.ui.views.topic;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Links the names on a topic's "Related topics" line to their pages.
 *
 * <p>A draft ends with a plain line of names, {@code Peter · Philip · The Church}, so that
 * writers need not know each page's address. A name links when it is the title of a topic,
 * ignoring case, accents, a leading "The" and anything in brackets; where several topics
 * share the title, the one in the page's own religion wins. A name with no page stays text,
 * and a name already written as a link is left as it is.
 *
 * @author Christa Claw
 * @version 1.3.3-SNAPSHOT
 * @since 1.3.3
 */
public final class TopicRelated {

    private static final String HEADING = "### Related topics";
    private static final String SEPARATOR = " · ";

    private TopicRelated() { }

    /**
     * @param aBody     a topic's body, as markdown
     * @param aReligion the topic's religion, preferred when titles repeat
     * @param theTopics every topic
     * @return the body with the related names linked
     */
    public static String link(final String aBody, final String aReligion, final List<TopicCatalog.Topic> theTopics) {
        final String[] lines = aBody.split("\n", -1);
        final StringBuilder out = new StringBuilder();
        int i = 0;
        while (i < lines.length) {
            out.append(lines[i]);
            if (!lines[i].strip().equals(HEADING)) {
                if (++i < lines.length) out.append('\n');
                continue;
            }
            // the names run on from the heading until a blank line or the next heading
            final List<String> run = new ArrayList<>();
            int j = i + 1;
            while (j < lines.length && !lines[j].isBlank() && !lines[j].startsWith("#")) run.add(lines[j++].strip());
            if (run.isEmpty()) { if (++i < lines.length) out.append('\n'); continue; }
            final List<String> linked = new ArrayList<>();
            for (final String name : String.join(" ", run).split(SEPARATOR)) {
                linked.add(linkOne(name.strip(), aReligion, theTopics));
            }
            out.append('\n').append(String.join(SEPARATOR, linked));
            i = j;
            if (i < lines.length) out.append('\n');
        }
        return out.toString();
    }

    /**
     * @param aName     one related name
     * @param aReligion the page's religion
     * @param theTopics every topic
     * @return the name as a link to its topic, or as it was
     */
    private static String linkOne(final String aName, final String aReligion, final List<TopicCatalog.Topic> theTopics) {
        if (aName.isEmpty() || aName.startsWith("[")) return aName;
        final String key = key(aName);
        TopicCatalog.Topic found = null;
        for (final TopicCatalog.Topic t : theTopics) {
            if (!key(t.title()).equals(key) && !key(t.slug().replace('-', ' ')).equals(key)) continue;
            if (found == null || t.religion().equals(aReligion)) found = t;
            if (t.religion().equals(aReligion)) break;
        }
        return Optional.ofNullable(found).map(t -> "[" + aName + "](" + TopicPaths.href(t) + ")").orElse(aName);
    }

    /**
     * @param aName a title or name
     * @return the name lower-cased, without accents, brackets, a leading "the" or punctuation
     */
    static String key(final String aName) {
        String k = Normalizer.normalize(aName, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        k = k.replaceAll("\\([^)]*\\)", " ").toLowerCase(Locale.ROOT)
            .replaceAll("[^\\p{L}\\p{N} ]", " ").replaceAll("\\s+", " ").strip();
        return k.startsWith("the ") ? k.substring(4) : k;
    }
}
