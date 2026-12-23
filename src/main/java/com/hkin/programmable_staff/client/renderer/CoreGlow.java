package com.hkin.programmable_staff.client.renderer;

/**
 * Brighten the crystal in its ordinary mesh pass. Additive eye sprites can
 * become opaque discs under shader packs, and a second face pass z-fights.
 */
record CoreGlow(int[][] colors) {
    private static final int STEPS = 8;

    static CoreGlow from(float[] vertices, int color) {
        int[][] ramp = new int[STEPS + 1][vertices.length / 32];
        for (int face = 0; face < ramp[0].length; face++) {
            int i = face * 32;
            float facing = Math.max(0, vertices[i + 5] * .8F - vertices[i + 6] * .22F + vertices[i + 7] * .55F);
            for (int step = 0; step <= STEPS; step++) {
                float amount = (.16F + .32F * facing) * step / STEPS;
                ramp[step][face] = 0xff000000 | lighten(color >> 16, amount) << 16
                        | lighten(color >> 8, amount) << 8 | lighten(color, amount);
            }
        }
        return new CoreGlow(ramp);
    }

    int[] sample(float charge) {
        return colors[Math.clamp(Math.round(charge * STEPS), 0, STEPS)];
    }

    private static int lighten(int channel, float amount) {
        int value = channel & 255;
        return value + Math.round((255 - value) * amount);
    }
}
