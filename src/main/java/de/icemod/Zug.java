package de.icemod;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** Ein ICE aus Block-Displays. 1 Block = 1 Meter. */
class Zug {
    private final ZugTyp typ;
    private BlockPos abgefertigt;
    private int warten;
    private static long zaehler = System.currentTimeMillis();

    final ServerLevel level;
    int zielKmh = 0;
    private double tempo = 0; // Blöcke pro Tick
    private final int wagen;
    private final String name = "ice_" + (zaehler++);
    private final List<Vec3> punkte = new ArrayList<>();
    private final List<Double> meter = new ArrayList<>();
    private Gleis kopf;
    private double position;

    private Zug(ZugTyp typ, ServerLevel level, int wagen) {
        this.typ = typ;
        this.level = level;
        this.wagen = wagen;
    }

    static Zug bauen(ZugTyp typ, ServerLevel level, BlockPos start, Direction blick, int wagen) {
        Direction[] e = Gleis.enden(Gleis.form(level, start));
        int vorne = e[0].getStepX() * blick.getStepX() + e[0].getStepZ() * blick.getStepZ()
            >= e[1].getStepX() * blick.getStepX() + e[1].getStepZ() * blick.getStepZ() ? 0 : 1;
        Zug zug = new Zug(typ, level, wagen);
        zug.kopf = new Gleis(start, e[vorne]);

        // Gleis hinter dem Zugkopf abgehen
        List<Vec3> hinten = new ArrayList<>();
        Gleis g = new Gleis(start, e[1 - vorne]);
        double laenge = 0;
        hinten.add(g.punkt(level));
        while (laenge < wagen * typ.abstand) {
            g = g.weiter(level);
            if (g == null) return null;
            Vec3 p = g.punkt(level);
            laenge += p.distanceTo(hinten.get(hinten.size() - 1));
            hinten.add(p);
        }
        Collections.reverse(hinten);
        hinten.forEach(zug::anhaengen);
        zug.position = zug.meter.get(zug.meter.size() - 1);
        for (int i = 0; i < wagen; i++) zug.wagenSpawnen(i);
        zug.bewegen();
        return zug;
    }

    private void anhaengen(Vec3 p) {
        meter.add(punkte.isEmpty() ? 0 : meter.get(meter.size() - 1) + p.distanceTo(punkte.get(punkte.size() - 1)));
        punkte.add(p);
    }

    private Vec3 bei(double m) {
        int i = Collections.binarySearch(meter, m);
        if (i >= 0) return punkte.get(i);
        i = -i - 1;
        if (i <= 0) return punkte.get(0);
        if (i >= punkte.size()) return punkte.get(punkte.size() - 1);
        double t = (m - meter.get(i - 1)) / (meter.get(i) - meter.get(i - 1));
        return punkte.get(i - 1).lerp(punkte.get(i), t);
    }

    Vec3 spitze() { return bei(position); }

    private boolean halt(BlockPos gleis) {
        BlockPos unten = gleis.below();
        if (level.getBlockState(unten).is(IceMod.HALTEPUNKT)) return !gleis.equals(abgefertigt);
        return level.getBlockState(unten).is(IceMod.SIGNAL) && !level.hasNeighborSignal(unten);
    }

    /** Abstand bis zum nächsten Halt oder Gleisende. */
    private double freieStrecke() {
        Gleis g = kopf;
        double d = meter.get(meter.size() - 1) - position;
        for (int n = 0; n < 450; n++) {
            if (halt(g.pos())) return d;
            Gleis next = g.weiter(level);
            if (next == null) return d;
            d += next.punkt(level).distanceTo(g.punkt(level));
            g = next;
        }
        return d;
    }

    void tick() {
        if (zielKmh == 0 && tempo == 0) return;
        double rest = freieStrecke();
        if (rest < 0.05) {
            tempo = 0;
            // Am Haltepunkt nach 10 Sekunden weiterfahren; Signale warten auf Redstone
            if (level.getBlockState(kopf.pos().below()).is(IceMod.HALTEPUNKT) && ++warten >= 200) {
                abgefertigt = kopf.pos();
                warten = 0;
            }
            return;
        }
        // Normale Schienen erlauben nur 80 km/h
        boolean schnell = level.getBlockState(kopf.pos()).is(IceMod.SCHIENE);
        double ziel = Math.min(zielKmh, schnell ? typ.maxKmh : 80) / 72.0; // km/h -> Blöcke pro Tick
        ziel = Math.min(ziel, Math.max(0.05, Math.sqrt(0.03 * rest)));
        tempo = tempo < ziel ? Math.min(ziel, tempo + 0.008) : Math.max(ziel, tempo - 0.03);
        double neu = position + Math.min(tempo, rest);
        while (meter.get(meter.size() - 1) < neu) {
            Gleis g = kopf.weiter(level);
            if (g == null) {
                neu = meter.get(meter.size() - 1);
                break;
            }
            kopf = g;
            anhaengen(g.punkt(level));
        }
        position = neu;
        while (meter.size() > 2 && meter.get(1) < position - wagen * typ.abstand - 10) {
            meter.remove(0);
            punkte.remove(0);
        }
        bewegen();
    }

    private void bewegen() {
        for (int i = 0; i < wagen; i++) {
            double mitte = position - i * typ.abstand - typ.abstand / 2;
            Vec3 v = bei(mitte + typ.abstand * 0.35), h = bei(mitte - typ.abstand * 0.35); // Drehgestelle
            Vec3 m = v.add(h).scale(0.5), d = v.subtract(h);
            double yaw = Math.toDegrees(Math.atan2(-d.x, d.z));
            double pitch = Math.toDegrees(-Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)));
            tp(name + "_" + i, m, yaw, pitch);
        }
        Vec3 sitz = bei(position - 5).add(0, 1.8, 0);
        Vec3 d = bei(position).subtract(bei(position - 9));
        tp(name + "_sitz", sitz, Math.toDegrees(Math.atan2(-d.x, d.z)), 0);
    }

    private void tp(String tag, Vec3 p, double yaw, double pitch) {
        befehl(String.format(Locale.ROOT, "tp @e[tag=%s] %.3f %.3f %.3f %.2f %.2f", tag, p.x, p.y, p.z, yaw, pitch));
    }

    private void befehl(String cmd) {
        MinecraftServer server = level.getServer();
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(),
            "execute in " + level.dimension().identifier() + " run " + cmd);
    }

    /** Quader relativ zur Wagenmitte; z zeigt nach vorne. */
    private void quader(int i, String block, double breite, double y, double hoehe, double z, double laenge) {
        Vec3 p = bei(position - i * typ.abstand - typ.abstand / 2);
        befehl(String.format(Locale.ROOT,
            "summon minecraft:block_display %.3f %.3f %.3f {Tags:[\"ice\",\"%s\",\"%s_%d\"],"
            + "block_state:\"minecraft:%s\",teleport_duration:2,view_range:4f,"
            + "transformation:{translation:[%.3ff,%.3ff,%.3ff],scale:[%.3ff,%.3ff,%.3ff],"
            + "left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f]}}",
            p.x, p.y, p.z, name, name, i, block, -breite / 2, y, z, breite, hoehe, laenge));
    }

    private void wagenSpawnen(int i) {
        boolean vorne = i == 0, hinten = i == wagen - 1;
        double halb = typ.abstand / 2 - 0.3;
        double z0 = hinten ? -halb + typ.nase : -halb;
        double z1 = vorne ? halb - typ.nase : halb;
        double l = z1 - z0;
        quader(i, "black_concrete", 2.4, 0.0, 0.8, -halb + 1.5, 3); // Drehgestelle
        quader(i, "black_concrete", 2.4, 0.0, 0.8, halb - 4.5, 3);
        if (typ == ZugTyp.DAMPF && vorne) { dampflok(i, halb); return; }
        if (typ == ZugTyp.GUETER && !vorne) { gueterwagen(i, halb); return; }
        quader(i, typ.rumpf, 2.95, 0.8, 2.7, z0, l);
        quader(i, typ.dach, 2.5, 3.5, 0.4, z0, l);
        quader(i, "black_concrete", 3.0, 2.2, 0.8, z0 + 0.8, l - 1.6); // Fenster
        quader(i, typ.streifen, 3.0, 1.7, 0.25, z0, l);
        if (typ == ZugTyp.SBAHN || typ == ZugTyp.REGIO) { // Türen
            quader(i, "light_gray_concrete", 3.02, 0.8, 2.3, -halb / 2, 1.4);
            quader(i, "light_gray_concrete", 3.02, 0.8, 2.3, halb / 2, 1.4);
        }
        if (vorne && typ.nase > 0) nase(i, 1, halb, "white_stained_glass");
        if (hinten && typ.nase > 0) nase(i, -1, halb, "red_stained_glass");
    }

    private void dampflok(int i, double halb) {
        quader(i, "black_concrete", 2.8, 0.8, 0.4, -halb, halb * 2);      // Rahmen
        quader(i, "black_concrete", 2.2, 1.2, 2.0, -1.5, halb + 0.5);     // Kessel
        quader(i, "black_concrete", 0.7, 3.2, 1.3, halb - 2.5, 0.7);      // Schornstein
        quader(i, "gold_block", 0.9, 3.2, 0.5, halb - 5, 0.9);            // Dampfdom
        quader(i, typ.rumpf, 2.9, 1.2, 2.6, -halb, halb - 1.5);           // Führerhaus
        quader(i, "black_concrete", 3.0, 2.4, 0.9, -halb + 0.6, halb - 3);
        quader(i, "red_concrete", 2.9, 0.6, 0.6, halb - 0.4, 0.4);        // Pufferbohle
    }

    private void gueterwagen(int i, double halb) {
        String[] farben = {"blue_concrete", "orange_concrete", "green_concrete", "red_concrete"};
        quader(i, "gray_concrete", 2.8, 0.8, 0.4, -halb, halb * 2);
        quader(i, farben[i % 4], 2.6, 1.2, 2.6, -halb + 0.5, halb - 0.7);
        quader(i, farben[(i + 1) % 4], 2.6, 1.2, 2.6, 0.2, halb - 0.7);
    }

    /** Stufenförmige Spitze mit der Länge typ.nase. */
    private void nase(int i, int richtung, double halb, String licht) {
        double stufe = typ.nase / 4.0;
        for (int s = 0; s < 4; s++) {
            double z = richtung > 0 ? halb - typ.nase + s * stufe : -halb + typ.nase - (s + 1) * stufe;
            double breite = 2.85 - s * 0.35, hoehe = 2.5 - s * 0.5;
            quader(i, typ.rumpf, breite, 0.8, hoehe, z, stufe);
            quader(i, typ.streifen, breite + 0.04, 1.2, 0.25, z, stufe);
            if (s < 2) quader(i, "black_concrete", breite - 0.3, 0.8 + hoehe, 0.3, z, stufe);
        }
        quader(i, licht, 1.7, 1.0, 0.3, richtung > 0 ? halb - 0.2 : -halb - 0.1, 0.3);
    }

    void hupen() {
        Vec3 p = spitze();
        befehl(String.format(Locale.ROOT,
            "playsound minecraft:item.goat_horn.sound.0 neutral @a %.1f %.1f %.1f 4 0.7", p.x, p.y, p.z));
    }

    void einsteigen(ServerPlayer player) {
        befehl("kill @e[tag=" + name + "_sitz]");
        Vec3 p = bei(position - 5).add(0, 1.8, 0);
        befehl(String.format(Locale.ROOT,
            "summon minecraft:item_display %.3f %.3f %.3f {Tags:[\"ice\",\"%s\",\"%s_sitz\"],teleport_duration:2}",
            p.x, p.y, p.z, name, name));
        befehl("ride " + player.getScoreboardName() + " mount @e[tag=" + name + "_sitz,limit=1]");
    }

    void entfernen() { befehl("kill @e[tag=" + name + "]"); }
}
