package de.icemod;

/** Alle Züge. Maße in Metern (= Blöcken). */
enum ZugTyp {
    ICE("ice_zug", 300, 25.6, 4, "white_concrete", "light_gray_concrete", "red_concrete", 4),
    TGV("tgv_zug", 300, 20.0, 5, "light_gray_concrete", "gray_concrete", "blue_concrete", 5),
    SHINKANSEN("shinkansen_zug", 285, 25.6, 4, "white_concrete", "white_concrete", "blue_concrete", 7),
    REGIO("regio_zug", 160, 26.8, 3, "red_concrete", "gray_concrete", "white_concrete", 1),
    SBAHN("sbahn_zug", 140, 17.0, 4, "red_concrete", "light_gray_concrete", "black_concrete", 1),
    DAMPF("dampf_zug", 100, 14.0, 4, "green_terracotta", "brown_terracotta", "yellow_terracotta", 0),
    GUETER("gueter_zug", 100, 15.0, 7, "red_terracotta", "gray_concrete", "yellow_concrete", 1);

    final String id, rumpf, dach, streifen;
    final int maxKmh, wagen, nase;
    final double abstand;

    ZugTyp(String id, int maxKmh, double abstand, int wagen, String rumpf, String dach, String streifen, int nase) {
        this.id = id; this.maxKmh = maxKmh; this.abstand = abstand; this.wagen = wagen;
        this.rumpf = rumpf; this.dach = dach; this.streifen = streifen; this.nase = nase;
    }
}
