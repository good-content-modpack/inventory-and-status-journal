package com.bettercontent.betterjournalinventory;

import com.bettercontent.journaltestsupport.CraftingExpectation;
import com.bettercontent.journaltestsupport.CraftingExpectation.Stack;
import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class CraftingExpectationTest {
    Stack s(String key,int count) { return new Stack(key,count,64); }
    List<Stack> honeyInputs() { return java.util.Collections.nCopies(4,s("honey_bottle",3)); }
    List<Stack> bottles() { return java.util.Collections.nCopies(4,s("glass_bottle",1)); }
    @Test void honeyRemaindersOccupyTheOnlyEmptyOutputCellBetweenCrafts() {
        var hotbar=List.of(s("honey_block",63),s("air",0));
        assertEquals(1,CraftingExpectation.crafts(List.of(),hotbar,honeyInputs(),bottles(),s("honey_block",1),3));
        assertEquals(63,hotbar.get(0).count()); // Oracle is read-only to its callers.
    }
    @Test void sameBoundaryWithoutRemaindersCompletesAllAvailableCrafts() {
        assertEquals(3,CraftingExpectation.crafts(List.of(),List.of(s("planks",63),s("air",0)),
            List.of(s("log",3)),List.of(s("air",0)),s("planks",4),3));
    }
    @Test void bagMergeThenHotbarRemaindersAlsoStopAtOneCraft() {
        assertEquals(1,CraftingExpectation.crafts(List.of(s("honey_block",63)),List.of(s("air",0)),
            honeyInputs(),bottles(),s("honey_block",1),3));
    }
    @Test void fullOutputStorageStopsBeforeAnyIngredientOrRemainderMutation() {
        assertEquals(0,CraftingExpectation.crafts(List.of(s("stone",64)),List.of(s("stone",64)),
            honeyInputs(),bottles(),s("honey_block",1),3));
    }
    @Test void remainderMergeSpaceLeavesOutputCellAvailable() {
        assertEquals(3,CraftingExpectation.crafts(List.of(),List.of(s("honey_block",63),s("air",0),s("glass_bottle",50)),
            honeyInputs(),bottles(),s("honey_block",1),3));
    }
    @Test void lastCraftRemaindersStayInEmptiedGridAndNeedNoStorage() {
        assertEquals(1,CraftingExpectation.crafts(List.of(),List.of(s("honey_block",63)),
            java.util.Collections.nCopies(4,s("honey_bottle",1)),bottles(),s("honey_block",1),1));
    }
    @Test void unequalNbtKeysCannotBeCountedAsMergeSpace() {
        assertEquals(0,CraftingExpectation.crafts(List.of(),List.of(s("planks{tag:a}",63)),
            List.of(s("log",3)),List.of(s("air",0)),s("planks{tag:b}",4),3));
    }
}
