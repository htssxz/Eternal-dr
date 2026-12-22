package com.eternaldream;

/** Ajustes rápidos do golpe. Mude aqui e recompile. */
public final class EDConfig {
    public static final int COOLDOWN_TICKS = 20 * 20; // 20 segundos
    public static final int MAX_RANGE = 64;           // alcance da mira
    public static final int CRATER_RADIUS = 14;       // raio da cratera
    public static final boolean DESTROY_BLOCKS = true;
    public static final int MAX_DEBRIS = 24;          // blocos arremessados (somem no ar)
    public static final float DAMAGE = 120.0f;        // dano no centro
    // alma: cada golpe enche a barra; cheia + outro golpe = colapso
    public static final int SOUL_PER_CAST = 40;       // de 100
    public static final float COLLAPSE_DAMAGE = 2.0f; // dano por pulso no colapso
    public static final int COLLAPSE_INTERVAL = 30;   // ticks entre pulsos
    private EDConfig() {}
}
