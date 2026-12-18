// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.api;

import com.vaadin.flow.i18n.I18NProvider;
import org.religioustext.app.i18n.LocaleUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;

/**
 * {@code GET /api/v1/guide?lang=…} — the explanations on the website's home page
 * ({@code AboutView}), for the phone app's "About & help" screen: what Common Root?
 * is, the display modes and reading orders and where they come from, where chapter
 * and verse breaks distort the text, the Qur'an's own structure, what an account
 * adds, the project, and support.
 *
 * <p>There is one source: the same {@code about.*} and {@code account.*} keys the
 * home page reads, in each of the site's languages, so a fix to a translation reaches
 * the site and the app with the same deploy.
 *
 * <p>Only what is true of the app is served. Left out: the home page's
 * "How to Use the Reader" (the website's columns), the intros to the modes and the
 * orders (both speak of a column header), and the paragraphs on the Qur'an's
 * revelation order and its order toggle, which the app does not have. The tables of
 * texts and sources, downloads, documents and contributors stay on the website.
 *
 * <p>{@link #SECTIONS} lists the keys; {@link #guide(Function)} fills them in for one
 * language.
 *
 * @author Christa Claw
 * @version 1.3.4-SNAPSHOT
 * @since 1.3.4
 */
@RestController
@RequestMapping("/api/v1")
public class ApiGuideController {

    /**
     * What a reader can do from an item or a section.
     *
     * @param kind  {@code mode} or {@code order} (set the reader so), {@code passage}
     *              (open the reader there), or {@code support}
     * @param value the mode or order token as the app's settings name it, or the
     *              passage's reference ({@code ISA.52.13-53.12}); empty for support
     * @param label the key of the button's text
     */
    record Action(String kind, String value, String label) { }

    /**
     * One card: a mode, an order, an example, a part of the Qur'an note.
     *
     * @param id         stable name, for the app's list keys
     * @param title      the key of its heading
     * @param subtitle   the key of its second line, or {@code null}
     * @param paragraphs the keys of its paragraphs
     * @param action     what it offers, or {@code null}
     */
    record Item(String id, String title, String subtitle, List<String> paragraphs, Action action) { }

    /**
     * One part of the guide.
     *
     * @param id         stable name
     * @param title      the key of its heading
     * @param paragraphs the keys of its opening paragraphs
     * @param items      its cards
     * @param bullets    the keys of a list under it
     * @param action     what it offers, or {@code null}
     */
    record Section(String id, String title, List<String> paragraphs, List<Item> items, List<String> bullets,
                   Action action) { }

    private static final String MODE_OPEN = "about.modes.openInReader";
    private static final String ORDER_OPEN = "about.orders.openInReader";
    private static final String PASSAGE_OPEN = "about.problems.openInReader";

    /** The guide, as keys, in the order the home page gives it. */
    static final List<Section> SECTIONS = List.of(
        new Section("intro", "about.hero.title", List.of("about.hero.subtitle"), List.of(), List.of(), null),
        new Section("modes", "about.modes.title", List.of(), List.of(
            mode("original", "original"),
            mode("simplified", "continuous"),
            mode("chapters", "chapters"),
            mode("verses", "verses"),
            mode("titles", "titles")), List.of(), null),
        new Section("orders", "about.orders.title", List.of(), List.of(
            order("canonical", "canon"),
            order("events", "chrono"),
            order("writing", "writing"),
            order("tanakh", "tanakh")), List.of(), null),
        new Section("problems", "about.problems.title", List.of("about.problems.intro"), List.of(
            problem("isaiah", "ISA.52.13-53.12"),
            problem("romans", "ROM.7.21-8.2"),
            problem("philippians", "PHP.4.10-13"),
            problem("jeremiah", "JER.29.10-14"),
            problem("john", "JHN.11.32-37"),
            new Item("callout", "about.problems.callout.title", null,
                List.of("about.problems.callout.p1", "about.problems.callout.p2"), null)), List.of(), null),
        new Section("quran", "about.quran.title", List.of("about.quran.intro"), List.of(
            quran("original", "p1"),
            quran("standardization", "p1", "p2"),
            quran("orders", "p1"),
            quran("meccaMedina", "p1", "p2"),
            quran("translations", "p1", "p2")), List.of(), null),
        new Section("account", "account.more.title", List.of("account.more.intro"), List.of(), List.of(
            "account.perk.notes", "account.perk.highlights", "account.perk.resume",
            "account.perk.topics", "account.perk.look", "account.perk.comments", "account.perk.app"), null),
        new Section("about", "about.about.title",
            List.of("about.about.p1", "about.about.p2", "about.about.p3"), List.of(), List.of(), null),
        new Section("support", "about.support.title", List.of("about.support.body"), List.of(), List.of(),
            new Action("support", "", "about.support.cta")));

    private static Item mode(final String aKey, final String aToken) {
        return new Item(aKey, "about.modes." + aKey + ".label", "about.modes." + aKey + ".subtitle",
            List.of("about.modes." + aKey + ".p1", "about.modes." + aKey + ".p2"),
            new Action("mode", aToken, MODE_OPEN));
    }

    private static Item order(final String aKey, final String aToken) {
        return new Item(aKey, "about.orders." + aKey + ".label", "about.orders." + aKey + ".subtitle",
            List.of("about.orders." + aKey + ".p1", "about.orders." + aKey + ".p2"),
            new Action("order", aToken, ORDER_OPEN));
    }

    private static Item problem(final String aKey, final String aRef) {
        return new Item(aKey, "about.problems." + aKey + ".title", "about.problems." + aKey + ".ref",
            List.of("about.problems." + aKey + ".p1", "about.problems." + aKey + ".p2"),
            new Action("passage", aRef, PASSAGE_OPEN));
    }

    private static Item quran(final String aKey, final String... theParagraphs) {
        final List<String> keys = new ArrayList<>();
        for (final String p : theParagraphs) keys.add("about.quran." + aKey + "." + p);
        return new Item(aKey, "about.quran." + aKey + ".title", null, keys, null);
    }

    private final I18NProvider translations;

    /** @param aTranslations the site's translations */
    @Autowired
    public ApiGuideController(final I18NProvider aTranslations) {
        this.translations = aTranslations;
    }

    /**
     * @param aLang optional language tag; English when absent or unknown
     * @return the guide in that language, cacheable for an hour
     */
    @GetMapping("/guide")
    public ResponseEntity<Map<String, Object>> guide(@RequestParam(value = "lang", required = false) final String aLang) {
        final Locale fromTag = LocaleUtil.fromTag(aLang);
        final Locale locale = fromTag == null ? LocaleUtil.EN : fromTag;
        final Map<String, Object> body = new LinkedHashMap<>();
        body.put("lang", locale.getLanguage());
        body.putAll(guide(key -> translations.getTranslation(key, locale)));
        return ResponseEntity.ok().cacheControl(CacheControl.maxAge(Duration.ofHours(1)).cachePublic()).body(body);
    }

    /**
     * @param aTranslator a key's text in the language asked for
     * @return {@code title} and {@code sections}, every key replaced by its text
     */
    static Map<String, Object> guide(final Function<String, String> aTranslator) {
        final Map<String, Object> body = new LinkedHashMap<>();
        body.put("title", aTranslator.apply("about.footer.aboutHelp"));
        final List<Map<String, Object>> sections = new ArrayList<>();
        for (final Section s : SECTIONS) {
            final Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", s.id());
            m.put("title", aTranslator.apply(s.title()));
            m.put("paragraphs", s.paragraphs().stream().map(aTranslator).toList());
            final List<Map<String, Object>> items = new ArrayList<>();
            for (final Item i : s.items()) {
                final Map<String, Object> im = new LinkedHashMap<>();
                im.put("id", i.id());
                im.put("title", aTranslator.apply(i.title()));
                if (i.subtitle() != null) im.put("subtitle", aTranslator.apply(i.subtitle()));
                im.put("paragraphs", i.paragraphs().stream().map(aTranslator).toList());
                if (i.action() != null) im.put("action", action(i.action(), aTranslator));
                items.add(im);
            }
            m.put("items", items);
            m.put("bullets", s.bullets().stream().map(aTranslator).toList());
            if (s.action() != null) m.put("action", action(s.action(), aTranslator));
            sections.add(m);
        }
        body.put("sections", sections);
        return body;
    }

    private static Map<String, Object> action(final Action anAction, final Function<String, String> aTranslator) {
        final Map<String, Object> m = new LinkedHashMap<>();
        m.put("kind", anAction.kind());
        if (!anAction.value().isEmpty()) m.put("value", anAction.value());
        m.put("label", aTranslator.apply(anAction.label()));
        return m;
    }

    /** @return every key the guide reads, for the test that each language has them all */
    static List<String> keys() {
        final List<String> keys = new ArrayList<>();
        keys.add("about.footer.aboutHelp");
        for (final Section s : SECTIONS) {
            keys.add(s.title());
            keys.addAll(s.paragraphs());
            keys.addAll(s.bullets());
            if (s.action() != null) keys.add(s.action().label());
            for (final Item i : s.items()) {
                keys.add(i.title());
                if (i.subtitle() != null) keys.add(i.subtitle());
                keys.addAll(i.paragraphs());
                if (i.action() != null) keys.add(i.action().label());
            }
        }
        return keys;
    }
}
