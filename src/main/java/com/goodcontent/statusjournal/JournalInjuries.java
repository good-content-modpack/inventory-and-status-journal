package com.goodcontent.statusjournal;

import com.goodcontent.deathsdoor.client.MendUi;
import com.goodcontent.deathsdoor.network.BodyView;
import com.goodcontent.deathsdoor.state.Region;
import net.minecraft.network.chat.Component;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Read-only presentation of the server's current injury contribution, not final attributes. */
final class JournalInjuries {
    static JournalInjuryPenalties penalties(BodyView body) {
        return JournalInjuryPenalties.supplied(body.region(Region.TORSO).reduction(),
            body.region(Region.LEFT_LEG).reduction(), body.region(Region.RIGHT_LEG).reduction(),
            body.region(Region.LEFT_ARM).reduction(), body.atDoor() ? body.probability() : 0, body.treatmentSeconds());
    }
    static List<Component> lines(BodyView body, boolean epicFight) {
        List<Component> lines = new ArrayList<>();
        lines.add(text("maims"));
        if (body == null) { lines.add(text("body_syncing")); return List.copyOf(lines); }
        var entries = MendUi.entries(body);
        if (entries.isEmpty()) { lines.add(text("no_maims")); return List.copyOf(lines); }
        for (var entry : entries) lines.add(Component.translatable("journal.status_journal.injury",
            Component.translatableWithFallback(entry.region().translationKey(), BodyView.label(entry.region())),
            Component.translatableWithFallback(entry.type().translationKey(), BodyView.label(entry.type())), entry.count()));
        lines.add(text("penalties"));
        var p = penalties(body);
        lines.add(text("health_penalty", percent(p.health())));
        lines.add(text("movement_penalty", percent(p.movement())));
        lines.add(text("arm_penalty", percent(p.arms())));
        if (epicFight) lines.add(text("geometry_penalty", percent(p.arms())));
        lines.add(body.atDoor() ? text("death_probability", percent(p.deathProbability()))
                : text("injury_risk_preview", percent(body.probability())));
        lines.add(text("treatment_seconds", String.format(Locale.ROOT, "%.1f", p.seconds())));
        return List.copyOf(lines);
    }
    private static Component text(String key, Object... args) {
        return Component.translatable("journal.status_journal." + key, args);
    }
    private static String percent(double value) { return String.format(Locale.ROOT, "%.1f%%", value * 100); }
    private JournalInjuries() {}
}
