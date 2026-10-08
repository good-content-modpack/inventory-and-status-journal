package com.bettercontent.betterjournalinventory;

import com.bettercontent.journaltestsupport.ContractLedger;
import org.junit.jupiter.api.Test;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

class ContractLedgerTest {
    @Test void transfersConserveCompleteStackIdentity() {
        var ledger = new ContractLedger();
        ledger.add("bag:0", "stone|{name:a}", 4);
        ledger.add("hotbar:0", "stone|{name:b}", 2);
        assertTrue(ContractLedger.matches(ledger.totals(), Map.of("stone|{name:a}", 4L, "stone|{name:b}", 2L), Map.of()));
        assertFalse(ContractLedger.matches(ledger.totals(), Map.of("stone|{name:a}", 6L), Map.of()));
    }
    @Test void aliasesCannotDoubleCountPhysicalStorage() {
        var ledger = new ContractLedger();
        ledger.add("bag:0", "stone", 3);
        assertThrows(IllegalArgumentException.class, () -> ledger.add("bag:0", "stone", 3));
    }
    @Test void recipeAccountingChecksInputsOutputsAndRemainders() {
        var before = Map.of("honey_bottle", 4L);
        var delta = Map.of("honey_bottle", -4L, "glass_bottle", 4L, "honey_block", 1L);
        assertTrue(ContractLedger.matches(before, Map.of("glass_bottle", 4L, "honey_block", 1L), delta));
        assertFalse(ContractLedger.matches(before, Map.of("honey_block", 1L), delta));
        assertThrows(IllegalArgumentException.class, () -> ContractLedger.apply(Map.of(), delta));
    }
    @Test void zeroCraftsCannotConsumeIngredients() {
        assertTrue(ContractLedger.matches(Map.of("log", 3L), Map.of("log", 3L), Map.of()));
        assertFalse(ContractLedger.matches(Map.of("log", 3L), Map.of("log", 2L), Map.of()));
    }
    @Test void rejectsNegativeCountsAndOverflow() {
        var ledger = new ContractLedger();
        assertThrows(IllegalArgumentException.class, () -> ledger.add("a", "x", -1));
        ledger.add("b", "x", Long.MAX_VALUE);
        assertThrows(ArithmeticException.class, () -> ledger.add("c", "x", 1));
    }
}
