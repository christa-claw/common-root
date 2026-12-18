package org.religioustext.app.ui.views;

import com.vaadin.flow.component.html.ListItem;
import com.vaadin.flow.component.html.UnorderedList;

import java.util.function.UnaryOperator;

/**
 * What a free account adds, as a short list: shown on the home page's
 * account block and on the Create Account page, so the two always agree.
 * Each line is an {@code account.perk.*} key in every language.
 */
final class AccountPerks {

    /** The perks, most useful first. */
    static final String[] KEYS = {
        "account.perk.notes",
        "account.perk.highlights",
        "account.perk.resume",
        "account.perk.topics",
        "account.perk.look",
        "account.perk.comments",
        "account.perk.app",
    };

    private AccountPerks() { }

    /**
     * The list, in the page's language.
     *
     * @param aT      translates a key
     * @param aColour the text colour (a CSS value)
     * @return the list
     */
    static UnorderedList list(final UnaryOperator<String> aT, final String aColour) {
        final UnorderedList ul = new UnorderedList();
        for (final String key : KEYS) {
            final ListItem li = new ListItem(aT.apply(key));
            li.getStyle().set("margin", "2px 0");
            ul.add(li);
        }
        ul.getStyle()
            .set("color", aColour).set("margin", "8px 0 0 0")
            .set("padding-inline-start", "20px")
            .set("font-size", "14px").set("line-height", "1.55");
        return ul;
    }
}
