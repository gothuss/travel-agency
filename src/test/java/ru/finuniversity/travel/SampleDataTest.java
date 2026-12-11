package ru.finuniversity.travel;

import static org.mockito.Mockito.*;

import java.time.Clock;
import org.junit.jupiter.api.Test;

class SampleDataTest {
    @Test
    void demoToursAreInsertedWhenExplicitlyEnabledAndEmpty() throws Exception {
        AccountService accounts = mock(AccountService.class);
        AgencyService agency = mock(AgencyService.class);
        TourRepository tours = mock(TourRepository.class);
        SampleData sampleData = new SampleData();
        var runner = sampleData.prepareData(accounts, agency, tours, Clock.systemUTC(), "example-password", true);

        when(tours.count()).thenReturn(0L, 4L);
        runner.run(null);
        runner.run(null);

        verify(agency, times(4)).saveTour(isNull(), any(TourForm.class));
        verify(accounts, times(2)).bootstrapAdmin("example-password");
    }
}

