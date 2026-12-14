package com.freddyold.fstaffcore.storage;

import org.junit.*;
import java.sql.*;
import static org.junit.Assert.*;
import static com.freddyold.fstaffcore.storage.ReportRepository.*;
import static com.freddyold.fstaffcore.storage.ReportRepository.State.*;

public class ReportRepositoryTest {
    private Connection db;
    @Before public void setup() throws Exception {
        db=DriverManager.getConnection("jdbc:sqlite::memory:");
        StorageManager.initializeSchema(db);
    }
    @After public void close() throws Exception { db.close(); }
    private int add(String author,String target) throws SQLException {
        return submit(db,author,author,target,target,"Test",1000L);
    }
    @Test public void receiptsNeverDiscloseAnotherAuthorsCase() throws Exception {
        int id = add("A","B");
        assertEquals("A",owner(db,id));
        assertNull(owner(db,id+1));
        assertTrue(receipts(db,"X",id).isEmpty());
        assertTrue(receipts(db,"X",0).isEmpty());
        assertTrue(decide(db,id,"staff",DISMISSED));
        assertEquals(new Receipt(id,"B",DISMISSED),receipts(db,"A",id).get(0));
    }
    @Test public void recentReceiptsDoNotHideOlderDirectMatches() throws Exception {
        for (int i=0;i<12;i++) assertTrue(decide(db,add("A","B"),"staff",RESOLVED));
        assertEquals(10,receipts(db,"A",0).size());
        assertEquals(12,receipts(db,"A",0).get(0).id());
        assertEquals(1,receipts(db,"A",1).get(0).id());
    }
    @Test public void oldestExcludesClosedCases() throws Exception {
        assertEquals(new Summary(0,0,0,0),summary(db));
        decide(db,add("a","b"),"staff",DISMISSED);
        decide(db,add("c","b"),"staff",RESOLVED);
        submit(db,"x","x","b","b","text",2000);
        assertEquals(new Summary(1,1,1,2000),summary(db));
    }
    @Test public void singleResolutionEvenWithTwoReviewers() throws Exception {
        int id=add("source","target");
        assertTrue(id>0);
        assertTrue(decide(db,id,"Moderator",RESOLVED));
        assertFalse(decide(db,id,"SomeoneElse",DISMISSED));
        assertEquals("Moderator",page(db,RESOLVED,true,"",0).tickets().get(0).reviewer());
        assertEquals(0,page(db,PENDING,true,"",0).total());
    }
    @Test public void duplicateCheckIsScopedAndEndsOnResolution() throws Exception {
        int id=add("A","B");
        assertEquals(DUPLICATE,add("A","B"));
        assertTrue(add("C","B")>0);
        assertTrue(decide(db,id,"staff",DISMISSED));
        assertTrue(add("A","B")>0);
        assertEquals(1,page(db,DISMISSED,false,"",0).total());
    }
    @Test public void capsOnlyTheAuthorAndCountsPending() throws Exception {
        for(int i=0;i<CAP;i++) assertTrue(add("A","B"+i)>0);
        assertEquals(FULL,add("A","Z"));
        assertTrue(add("X","Z")>0);
        assertTrue(decide(db,1,"S",RESOLVED));
        assertTrue(add("A","Z")>0);
    }
    @Test public void stableTiesAndLiteralSearch() throws Exception {
        for(int i=0;i<31;i++) add("user"+i,i==1 ? "one_x" : "Others");
        assertEquals(29,page(db,PENDING,true,"",999).tickets().get(0).id());
        assertEquals(31,page(db,PENDING,false,"",-1).tickets().get(0).id());
        assertEquals(1,page(db,PENDING,false,"ONE_",0).total());
        assertEquals(0,page(db,PENDING,false,"%",0).total());
        assertEquals(0,page(db,PENDING,false,"' OR 1=1",0).total());
    }
}
