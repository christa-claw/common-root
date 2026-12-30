// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.ui.views.topic;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.select.Select;
import org.religioustext.app.service.NamedAclService.AccessorOption;
import org.religioustext.app.service.NamedAclService.AceRow;
import org.religioustext.app.service.NamedAclService.AclSummary;
import org.religioustext.app.service.TopicAccess;
import org.religioustext.app.service.TopicAclEditor;
import org.religioustext.app.service.TopicAclEditor.Grant;

import java.util.ArrayList;
import java.util.List;

/**
 * The topic-context ACL editor (docs/access-control.md §4a, mode 2), opened from the "Access"
 * link under a topic's breadcrumb. Admin only, and in English like the rest of the admin pages.
 *
 * <p>It says where the topic's access comes from and lists that ACL's grants. Changes to the
 * grants are STAGED in the dialog and applied together by Save, which copies the ACL into the
 * topic's own custom one first; Cancel discards them. "Use" (point the topic at a shared ACL:
 * the system default, a group's, or any named one) and "Reset to inherited" are actions of their
 * own and apply at once. Each closes the dialog and redraws the page.
 *
 * @author Christa Claw
 * @version 1.3.13-SNAPSHOT
 * @since 1.3.13
 */
final class TopicAclDialog extends Dialog {

    private static final List<String> LEVELS = List.of("none", "browse", "read", "write", "delete");

    /** One grant as shown and edited in the dialog, before Save. */
    private static final class Staged {
        private final String kind;
        private final String id;
        private final String label;
        private String level;

        private Staged(final String aKind, final String anId, final String aLabel, final String aLevel) {
            this.kind = aKind;
            this.id = anId;
            this.label = aLabel;
            this.level = aLevel;
        }

        private Grant grant() { return new Grant(kind, id, level); }
    }

    private final TopicAclEditor editor;
    private final TopicCatalog.Topic topic;
    private final String email;
    private final Runnable afterChange;
    private final Div rows = new Div();
    private final Button save = new Button("Save");
    private final List<Staged> staged = new ArrayList<>();
    private final List<Grant> original = new ArrayList<>();
    private final List<AccessorOption> addable = new ArrayList<>();
    private final ComboBox<AccessorOption> picker = new ComboBox<>();

    /**
     * @param anEditor       the topic ACL operations
     * @param aTopic         the topic, in English
     * @param anEmail        the signed-in admin's email
     * @param afterTheChange run after a change is applied, to redraw the page
     */
    TopicAclDialog(final TopicAclEditor anEditor, final TopicCatalog.Topic aTopic,
                   final String anEmail, final Runnable afterTheChange) {
        this.editor = anEditor;
        this.topic = aTopic;
        this.email = anEmail;
        this.afterChange = afterTheChange == null ? () -> { } : afterTheChange;
        setHeaderTitle("Access — " + aTopic.title());
        setWidth("520px");
        setMaxWidth("94vw");
        setDraggable(true);
        setResizable(true);
        build();
    }

    /**
     * @param aState the topic's access as the editor sees it
     * @return the dialog's first line: where the topic's access comes from
     */
    static String sourceLine(final TopicAclEditor.State aState) {
        return switch (aState.source()) {
            case OWN -> aState.custom()
                ? "This topic has its own access (a custom copy). Only this topic, and subtopics"
                    + " that inherit from it, are affected by changes here."
                : "This topic uses the shared ACL “" + aState.acl() + "”. Saving a change here"
                    + " gives it its own copy; the shared ACL is not changed.";
            case PARENT -> "Inherited from the parent topic “" + aState.fromTitle() + "” ("
                + (aState.custom() ? "its own custom access" : "shared ACL “" + aState.acl() + "”")
                + "). Saving a change here gives this topic its own copy.";
            case GROUP -> "Inherited from the shared ACL “" + aState.acl() + "”, used by its"
                + " religion's topics. Saving a change here gives this topic its own copy.";
            case NONE -> "No ACL applies, so the site's default rule does: signed-in readers may"
                + " read, others may not. Saving a change here gives this topic its own copy.";
        };
    }

    private void build() {
        final TopicAclEditor.State state;
        try {
            state = editor.state(email, topic);
            addable.addAll(editor.availableAccessors(email, topic));
        } catch (final RuntimeException ex) {
            add(new Span(ex.getMessage()));
            return;
        }
        final Span source = new Span(sourceLine(state));
        source.getStyle().set("color", "var(--lumo-secondary-text-color)").set("font-size", "13px")
            .set("display", "block").set("margin-bottom", "10px").set("line-height", "1.5");
        if (state.entries() != null) {
            for (final AceRow r : state.entries().entries()) {
                staged.add(new Staged(r.accessorKind(), r.accessorId(), accessorLabel(r), r.basicLevel()));
                original.add(new Grant(r.accessorKind(), r.accessorId(), r.basicLevel()));
            }
        }
        add(source, rows, addRow(), sharedRow());
        renderRows();

        save.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        save.addClickListener(e -> apply(() -> editor.saveGrants(email, topic,
            staged.stream().map(Staged::grant).toList())));
        if (state.source() == TopicAccess.Source.OWN) {
            final Button reset = new Button("Reset to inherited", e -> apply(() -> editor.reset(email, topic)));
            reset.addThemeVariants(ButtonVariant.LUMO_TERTIARY);
            getFooter().add(reset);
        }
        getFooter().add(new Button("Cancel", e -> close()), save);
        updateSave();
    }

    /** Apply one change to the database, then close and redraw the page. */
    private void apply(final Runnable aChange) {
        try {
            aChange.run();
            Notification.show("Access updated");
            close();
            afterChange.run();
        } catch (final RuntimeException ex) {
            Notification.show(ex.getMessage());
        }
    }

    /** Save is offered only when the staged grants differ from what the topic uses now. */
    private void updateSave() {
        save.setEnabled(!staged.stream().map(Staged::grant).toList().equals(original));
    }

    private void renderRows() {
        rows.removeAll();
        for (final Staged s : staged) rows.add(aceRow(s));
        picker.setItems(addable);
        updateSave();
    }

    private Div aceRow(final Staged aStaged) {
        final Div r = row();
        r.getStyle().set("justify-content", "space-between");
        final Span who = new Span(aStaged.label);
        who.getStyle().set("font-size", "14px");

        final Select<String> level = new Select<>();
        level.setItems(LEVELS);
        level.setValue(aStaged.level);
        level.setWidth("120px");
        level.addValueChangeListener(e -> {
            if (!e.isFromClient()) return;
            aStaged.level = e.getValue();
            updateSave();
        });

        final Button remove = new Button(VaadinIcon.TRASH.create(), e -> {
            staged.remove(aStaged);
            addable.add(new AccessorOption(aStaged.kind, aStaged.id, aStaged.label));
            renderRows();
        });
        remove.addThemeVariants(ButtonVariant.LUMO_TERTIARY_INLINE, ButtonVariant.LUMO_SMALL);
        remove.setAriaLabel("Remove");
        remove.setTooltipText("Remove");

        final Div controls = new Div(level, remove);
        controls.getStyle().set("display", "flex").set("align-items", "center").set("gap", "6px");
        r.add(who, controls);
        return r;
    }

    /** Add an accessor with a level — staged like any other change until Save. */
    private Div addRow() {
        final Div r = row();
        r.getStyle().set("margin-top", "12px").set("padding-top", "12px")
            .set("border-top", "0.5px solid var(--lumo-contrast-10pct)");
        picker.setItemLabelGenerator(AccessorOption::label);
        picker.setPlaceholder("Add a person, group, or role…");
        picker.getStyle().set("flex", "1");
        final Select<String> level = new Select<>();
        level.setItems(LEVELS);
        level.setValue("read");
        level.setWidth("120px");
        final Button add = new Button("Add", e -> {
            final AccessorOption sel = picker.getValue();
            if (sel == null) return;
            staged.add(new Staged(sel.accessorKind(), sel.accessorId(), sel.label(), level.getValue()));
            addable.remove(sel);
            picker.clear();
            renderRows();
        });
        add.addThemeVariants(ButtonVariant.LUMO_TERTIARY);
        r.add(picker, level, add);
        return r;
    }

    /** Point the topic at a shared ACL — applied at once, like Reset; staged edits are dropped. */
    private Div sharedRow() {
        final Div r = row();
        r.getStyle().set("margin-top", "12px").set("padding-top", "12px")
            .set("border-top", "0.5px solid var(--lumo-contrast-10pct)");
        final ComboBox<AclSummary> shared = new ComboBox<>();
        shared.setItems(editor.sharedAcls(email));
        shared.setItemLabelGenerator(s -> s.label() != null && !s.label().isBlank() ? s.label() : s.name());
        shared.setPlaceholder("Use a shared ACL…");
        shared.getStyle().set("flex", "1");
        final Button use = new Button("Use", e -> {
            final AclSummary sel = shared.getValue();
            if (sel == null) return;
            apply(() -> editor.useShared(email, topic, sel.id()));
        });
        use.addThemeVariants(ButtonVariant.LUMO_TERTIARY);
        r.add(shared, use);
        return r;
    }

    private static Div row() {
        final Div r = new Div();
        r.getStyle().set("display", "flex").set("align-items", "center").set("gap", "8px").set("padding", "4px 0");
        return r;
    }

    private static String accessorLabel(final AceRow aRow) {
        return switch (aRow.accessorKind()) {
            case "world" -> "Everyone";
            case "users" -> "Signed-in users";
            case "owner" -> "Owner";
            case "role"  -> aRow.accessorId();
            default      -> aRow.accessorLabel() != null ? aRow.accessorLabel() : aRow.accessorId();
        };
    }
}
