import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { AdvisorCredits } from './advisor-credits';

describe('AdvisorCredits', () => {
  it('explains why the credit requests could not be loaded', () => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    const page = TestBed.createComponent(AdvisorCredits).componentInstance;
    const http = TestBed.inject(HttpTestingController);

    http.expectOne(r => r.url.endsWith('/credits/stats')).flush(
      { pending: 0, accepted: 0, rejected: 0, averageDecisionSeconds: 0 });
    http.expectOne(r => r.url.endsWith('/credits')).flush('', { status: 503, statusText: 'Unavailable' });

    expect(page.message()).toBe('Could not load the credit requests.');
  });
});
