package com.aminio.medicare;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.aminio.medicare.domain.DoseStateMachine;
import com.aminio.medicare.domain.DoseStateMachine.DoseAction;
import com.aminio.medicare.model.DoseEvent;
import com.aminio.medicare.model.Enums.DoseStatus;

import org.junit.Test;

import java.util.List;

/** Unit tests for the dose state machine (pure logic, mirrors Main5). */
public class DoseStateMachineTest {

    @Test
    public void upcomingAllowsAllMarkActions() {
        List<DoseAction> a = DoseStateMachine.allowedActions(DoseStatus.UPCOMING);
        assertTrue(a.contains(DoseAction.TAKEN));
        assertTrue(a.contains(DoseAction.SKIPPED));
        assertTrue(a.contains(DoseAction.FORGOTTEN));
        assertTrue(a.contains(DoseAction.CANCEL));
        assertFalse(a.contains(DoseAction.CORRECT));
    }

    @Test
    public void actedStatesAllowOnlyCorrect() {
        for (DoseStatus s : new DoseStatus[]{DoseStatus.TAKEN, DoseStatus.FORGOTTEN, DoseStatus.SKIPPED}) {
            List<DoseAction> a = DoseStateMachine.allowedActions(s);
            assertTrue("only correct from " + s, a.size() == 1 && a.contains(DoseAction.CORRECT));
        }
    }

    @Test
    public void cancelledIsTerminal() {
        assertTrue(DoseStateMachine.allowedActions(DoseStatus.CANCELLED).isEmpty());
    }

    @Test
    public void overdueIsDerivedOnlyForUpcoming() {
        DoseEvent d = new DoseEvent();
        long now = 1_000_000L;
        d.status = DoseStatus.UPCOMING;
        d.scheduledAt = now - 1;
        assertTrue(DoseStateMachine.isOverdue(d, now));
        d.scheduledAt = now + 1;
        assertFalse(DoseStateMachine.isOverdue(d, now));
        d.status = DoseStatus.TAKEN;
        d.scheduledAt = now - 100;
        assertFalse("acted dose is never overdue", DoseStateMachine.isOverdue(d, now));
    }

    @Test
    public void cannotCorrectUpcoming() {
        boolean threw = false;
        try {
            DoseStateMachine.validateCorrection(DoseStatus.UPCOMING, DoseStatus.TAKEN);
        } catch (RuntimeException e) {
            threw = true;
        }
        assertTrue(threw);
    }

    @Test
    public void cannotCorrectCancelled() {
        boolean threw = false;
        try {
            DoseStateMachine.validateCorrection(DoseStatus.CANCELLED, DoseStatus.TAKEN);
        } catch (RuntimeException e) {
            threw = true;
        }
        assertTrue(threw);
    }
}
