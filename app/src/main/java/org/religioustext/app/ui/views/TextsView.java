// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.ui.views;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.HasDynamicTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.server.auth.AnonymousAllowed;

import org.religioustext.app.i18n.LocaleUtil;
import org.religioustext.app.service.TextQueryService;
import org.religioustext.app.ui.views.TextCatalogue.Card;
import org.religioustext.app.ui.views.TextCatalogue.Section;
import org.religioustext.app.ui.views.reader.CommentaryEditions;

import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * {@code /texts}: every text the corpus holds, one card per work — Bibles by language,
 * the translation lineage, interlinear editions, the Qur'an, the hadith collections, the
 * Latter-day Saint works, and the commentaries by tradition.
 *
 * <p>The cards used to be written into the front page by hand, which is why the eight
 * riwāyāt and every commentary had none. Here they come from the catalogue
 * ({@link TextCatalogue}): a newly ingested text appears on its own and a withdrawn one
 * disappears with it. The front page keeps a one-line count linking here.
 *
 * @author Christa Claw
 * @version 1.2.8-SNAPSHOT
 * @since 1.2.8
 */
@Route("texts")
@AnonymousAllowed
public class TextsView extends VerticalLayout implements HasDynamicTitle {

    /** Licence kinds that read as a phrase in the reader's language. */
    private static final Map<String, String> LICENCE_KEYS = Map.of(
        "pd", "about.license.publicDomain", "licensed", "about.license.licensed",
        "pdRegional", "about.license.publicDomainRegional", "hadith", "about.license.hadith",
        "hadithMachine", "about.license.hadithMachine");

    /** Section → its heading key, and the note under it when there is one. */
    private static final Map<Section, String[]> HEADINGS = Map.ofEntries(
        Map.entry(Section.BIBLE, new String[] {"about.texts.bibleHeader", null}),
        Map.entry(Section.GLOSS, new String[] {"about.texts.glossHeader", "about.texts.glossNote"}),
        Map.entry(Section.ETHIOPIC, new String[] {"about.texts.ethiopicHeader", "about.texts.ethiopicNote"}),
        Map.entry(Section.QURAN, new String[] {"about.texts.quranHeader", null}),
        Map.entry(Section.HADITH, new String[] {"about.texts.hadithHeader", "about.texts.hadithNote"}),
        Map.entry(Section.LDS, new String[] {"about.texts.ldsHeader", "about.texts.ldsNote"}),
        Map.entry(Section.COMMENTARY_JEWISH, new String[] {"texts.commentary.jewish", null}),
        Map.entry(Section.COMMENTARY_CATHOLIC, new String[] {"texts.commentary.catholic", null}),
        Map.entry(Section.COMMENTARY_ORTHODOX, new String[] {"texts.commentary.orthodox", null}),
        Map.entry(Section.COMMENTARY_PROTESTANT, new String[] {"texts.commentary.protestant", null}),
        Map.entry(Section.COMMENTARY_OTHER, new String[] {"texts.commentary.other", null}));

    private final TextQueryService textQuery;
    private final Div page = new Div();

    /**
     * @param aBuildInfo  the build identity, for the shared header
     * @param aTextQuery  the corpus catalogue
     */
    public TextsView(final BuildInfo aBuildInfo, final TextQueryService aTextQuery) {
        textQuery = aTextQuery;
        setSizeFull();
        setPadding(false);
        setSpacing(false);
        getStyle().set("overflow-y", "auto").set("overflow-x", "hidden");
        page.setWidthFull();
        page.getStyle().set("padding", "40px 10% 64px").set("box-sizing", "border-box")
            .set("background", "var(--cr-surface-2, #f0f4f8)");
        add(new SiteHeader(aBuildInfo), page);
        render();
    }

    /** {@inheritDoc} */
    @Override
    public String getPageTitle() {
        return t("edition.allTexts") + " | Common Root?";
    }

    /**
     * The cards by section, or an empty map when the catalogue cannot be read. Shared with
     * the front page's count, so the two never disagree.
     *
     * @param aTextQuery the corpus catalogue
     * @param theStartsFlag whether to look up where each commentary starts (only the
     *                      texts page's reader links need it)
     * @return the sections in page order
     */
    static Map<Section, List<Card>> sections(final TextQueryService aTextQuery, final boolean theStartsFlag) {
        try {
            return TextCatalogue.fromClasspath(CommentaryEditions.map())
                .build(aTextQuery.listSources(), theStartsFlag ? aTextQuery.commentaryStarts() : Map.of());
        } catch (final RuntimeException ex) {
            return Map.of();   // BaseX unreachable: the page says so rather than failing
        }
    }

    /**
     * How many works and languages the sections hold, as the front page and this page's
     * lead show them.
     *
     * @param theSections the sections
     * @return {works, languages}
     */
    static int[] counts(final Map<Section, List<Card>> theSections) {
        final Set<String> languages = new LinkedHashSet<>();
        int works = 0;
        for (final List<Card> cards : theSections.values()) {
            works += cards.size();
            for (final Card c : cards) {
                for (final String k : c.languageKeys()) {
                    languages.add(k.replace("englishCatholic", "english"));
                }
            }
        }
        return new int[] {works, languages.size()};
    }

    private void render() {
        final Map<Section, List<Card>> sections = sections(textQuery, true);
        final int[] counts = counts(sections);
        page.add(title(new H1(t("edition.allTexts"))));
        page.add(note(getTranslation("texts.lead", LocaleUtil.currentLocale(), counts[0], counts[1]), "14px"));
        if (sections.isEmpty()) {
            page.add(note(t("texts.unavailable"), "14px"));
            return;
        }
        boolean commentaryHeaderShown = false;
        for (final Map.Entry<Section, List<Card>> e : sections.entrySet()) {
            final Section section = e.getKey();
            if (section.isCommentary() && !commentaryHeaderShown) {
                page.add(title(new H2(t("texts.commentaryHeader"))));
                page.add(note(t("texts.commentaryIntro"), "14px"));
                commentaryHeaderShown = true;
            }
            final String[] heading = HEADINGS.get(section);
            page.add(subheading(t(heading[0])));
            page.add(grid(section == Section.BIBLE ? byLanguage(e.getValue()) : e.getValue()));
            if (heading[1] != null) page.add(note(t(heading[1]), "12px"));
            if (section == Section.BIBLE) page.add(LineageSection.build(this::t));
        }
        page.add(subheading(t("about.texts.comingHeader")), comingSoon());
        removedTexts();
    }

    /** "Removed texts": every edition that was public and came off the site, with the day
     *  and the reason, under the anchor {@code #removed} that the reader's notice and a
     *  removed edition's page link to. Nothing when none has been removed. */
    private void removedTexts() {
        final List<org.religioustext.app.service.RemovedEditions.Removed> gone =
            org.religioustext.app.service.RemovedEditions.shared().all();
        if (gone.isEmpty()) return;
        final H2 heading = new H2(t("texts.removed.heading"));
        heading.setId("removed");
        page.add(title(heading));
        page.add(note(t("texts.removed.intro"), "14px"));
        final Div list = new Div();
        list.getStyle().set("display", "flex").set("flex-direction", "column").set("gap", "10px")
            .set("max-width", "760px");
        for (final org.religioustext.app.service.RemovedEditions.Removed r : gone) {
            final Div row = new Div();
            row.getStyle().set("background", "var(--cr-surface, white)").set("border-radius", "8px")
                .set("padding", "10px 14px").set("border-left", "3px solid #b0b8c4");
            final Span name = new Span(r.name());
            name.getStyle().set("font-weight", "600").set("color", "var(--cr-ink-navy, #1a3a5c)");
            final Paragraph why = new Paragraph(getTranslation("texts.removed.when", LocaleUtil.currentLocale(),
                org.religioustext.app.ui.views.reader.RemovedNotice.date(r.removed(), LocaleUtil.currentLocale()),
                t(r.reasonKey())));
            why.getStyle().set("margin", "4px 0 0").set("font-size", "13px").set("color", "var(--cr-ink-2, #555)");
            row.add(name, why);
            list.add(row);
        }
        page.add(list);
    }

    /** Bibles by the English name of their language (fixed, so the grid reads the same in
     *  every interface language), then by abbreviation. */
    private List<Card> byLanguage(final List<Card> theCards) {
        return theCards.stream()
            .sorted(Comparator.comparing((Card c) -> AboutCards.languageName(c.languageKeys().get(0),
                    Locale.ENGLISH, (k, l) -> getTranslation(k, l)))
                .thenComparing(Card::abbr))
            .toList();
    }

    private Div grid(final List<Card> theCards) {
        final Div grid = new Div();
        grid.getStyle().set("display", "grid")
            .set("grid-template-columns", "repeat(auto-fit, minmax(280px, 1fr))")
            .set("gap", "12px").set("margin-bottom", "16px");
        for (final Card c : theCards) {
            grid.add(TextCard.of(c.abbr(), c.name(), meta(c), c.readerHref(), this::t));
        }
        return grid;
    }

    /** "Hebrew + English · 1862 · Public Domain". */
    private String meta(final Card aCard) {
        final Locale locale = LocaleUtil.currentLocale();
        final String languages = aCard.languageKeys().stream()
            .map(k -> AboutCards.languageName(k, locale, (key, l) -> getTranslation(key, l)))
            .collect(Collectors.joining(" + "));
        final String licence = List.of(aCard.licence().split(" / ")).stream()
            .filter(s -> !s.isBlank())
            .map(s -> LICENCE_KEYS.containsKey(s) ? t(LICENCE_KEYS.get(s)) : s)
            .collect(Collectors.joining(" / "));
        final StringBuilder meta = new StringBuilder(languages);
        if (!aCard.year().isBlank()) meta.append(" · ").append(aCard.year());
        if (!licence.isBlank()) meta.append(" · ").append(licence);
        return meta.toString();
    }

    private static Component title(final Component aHeading) {
        aHeading.getElement().getStyle()
            .set("color", "var(--cr-ink-navy, #1a3a5c)").set("margin", "24px 0 8px 0")
            .set("border-bottom", "3px solid #c9a84c").set("padding-bottom", "8px")
            .set("display", "inline-block");
        return aHeading;
    }

    private static H3 subheading(final String aText) {
        final H3 h = new H3(aText);
        h.getStyle().set("color", "var(--cr-ink-navy, #1a3a5c)").set("margin", "24px 0 12px 0")
            .set("font-size", "17px");
        return h;
    }

    private static Paragraph note(final String aText, final String aSize) {
        final Paragraph p = new Paragraph(aText);
        p.getStyle().set("color", "var(--cr-ink-2, #555)").set("font-size", aSize)
            .set("margin", "0 0 16px").set("max-width", "760px").set("line-height", "1.6");
        return p;
    }

    private String t(final String aKey) {
        return getTranslation(aKey, LocaleUtil.currentLocale());
    }

    /** The "coming soon" badges, carried over from the front page. Anything listed here
     *  must come out when it lands: a badge for a text that already has a card is wrong. */
    private Div comingSoon() {
        final Div coming = new Div();
        coming.getStyle().set("display", "flex").set("flex-wrap", "wrap").set("gap", "10px");
        for (final String key : new String[] {"about.texts.comingQuran", "about.texts.comingMore"}) {
            final Span badge = new Span("\u23F3 " + t(key));
            badge.getStyle()
                .set("background", "var(--cr-surface, white)").set("border", "1px solid #c9a84c")
                .set("color", "var(--cr-ink-navy, #1a3a5c)").set("padding", "4px 12px")
                .set("border-radius", "20px").set("font-size", "13px");
            coming.add(badge);
        }
        return coming;
    }
}
