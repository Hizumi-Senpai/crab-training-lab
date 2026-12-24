package com.keida.ctl;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.keida.ctl.BankVisit.Action.*;
public class BankVisitTest {
    @Test public void firstVisitAndReopenDoNotRequireContainerEvent(){
        var gate=new BankVisit();
        assertEquals(NONE,gate.tick(false,true,true,false));
        assertEquals(NONE,gate.tick(true,false,true,false));
        assertEquals(NONE,gate.tick(true,true,true,false));
        assertEquals(OPEN,gate.tick(true,true,false,false));
        assertEquals(NONE,gate.tick(true,true,false,false));
        assertEquals(REFRESH,gate.tick(true,true,true,false));
        assertEquals(NONE,gate.tick(false,true,false,false));
        assertEquals(NONE,gate.tick(true,true,false,false));
        assertEquals(OPEN,gate.tick(true,true,false,false));
    }
    @Test public void forgettingSuppressesUntilBankClosesAndResetClearsState(){
        var gate=new BankVisit();
        gate.tick(true,true,false,false);
        assertEquals(OPEN,gate.tick(true,true,false,false));
        assertEquals(NONE,gate.tick(true,true,true,true));
        assertEquals(NONE,gate.tick(true,true,true,false));
        gate.tick(false,true,false,false);
        gate.tick(true,true,false,false);
        assertEquals(OPEN,gate.tick(true,true,false,false));
        gate.reset();
        assertEquals(NONE,gate.tick(true,true,false,false));
        assertEquals(OPEN,gate.tick(true,true,false,false));
    }
}
