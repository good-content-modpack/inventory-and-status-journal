package com.bettercontent.betterjournalinventory;

/** Composes only server-supplied reductions; no local tuning or injury-count formulas. */
record JournalInjuryPenalties(double health, double movement, double arms, double deathProbability, double seconds) {
    static JournalInjuryPenalties supplied(double torso, double leftLeg, double rightLeg,
            double combinedArms, double deathProbability, double seconds) {
        return new JournalInjuryPenalties(torso, Math.min(1, leftLeg + rightLeg), combinedArms, deathProbability, seconds);
    }
}
