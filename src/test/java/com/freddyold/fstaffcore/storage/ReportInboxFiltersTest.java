package com.freddyold.fstaffcore.storage;

import org.junit.Test;
import java.sql.DriverManager;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static com.freddyold.fstaffcore.storage.ReportRepository.State.PENDING;
import static com.freddyold.fstaffcore.storage.ReportRepository.State.RESOLVED;
import static org.junit.Assert.*;

public class ReportInboxFiltersTest {
    @Test public void dateBookmarkTextAndStateIntersectBeforeCountingAndPaging() throws Exception {
        try (var db=DriverManager.getConnection("jdbc:sqlite::memory:")) {
            StorageManager.initializeSchema(db);
            int old=ReportRepository.submit(db,"a","Alice","x","Target","old",1000);
            int border=ReportRepository.submit(db,"b","Bob","x","Target","cutoff",2000);
            int fresh=ReportRepository.submit(db,"c","Charlie","x","Target","new",3000);
            int other=ReportRepository.submit(db,"d","David","y","Different","other",4000);
            int resolved=ReportRepository.submit(db,"e","Eva","x","Target","new",5000);
            assertTrue(ReportRepository.decide(db,resolved,"Staff",RESOLVED));

            var marked=Set.of(old,border,other,resolved);
            var page=ReportRepository.page(db,PENDING,false,"TARGET",99,2000,marked);
            assertEquals(1,page.total());
            assertEquals(0,page.number());
            assertEquals(border,page.tickets().get(0).id());
            assertEquals(0,ReportRepository.page(db,PENDING,false,"",0,0,Set.of()).total());

            var noBookmarkFilter=ReportRepository.page(db,PENDING,false,"TARGET",0,2000,null);
            assertEquals(List.of(fresh,border),noBookmarkFilter.tickets().stream()
                    .map(ReportRepository.Ticket::id).toList());
        }
    }

    @Test public void personalIdFilterIsBounded() throws Exception {
        try (var db=DriverManager.getConnection("jdbc:sqlite::memory:")) {
            var tooMany=IntStream.range(0,ReportRepository.BOOKMARK_LIMIT+1).boxed().collect(Collectors.toSet());
            assertThrows(IllegalArgumentException.class,
                    () -> ReportRepository.page(db,PENDING,false,"",0,0,tooMany));
        }
    }
}
