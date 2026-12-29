import { TestBed } from '@angular/core/testing';
import { HttpErrorResponse, provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Auth } from '../auth';
import { API } from '../config';
import { BankService, errorText } from './bank';

describe('BankService', () => {
  let advisor = false;
  let bank: BankService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(), provideHttpClientTesting(),
        { provide: Auth, useValue: { hasRole: (role: string) => advisor && role === 'ADVISOR' } }
      ]
    });
    bank = TestBed.inject(BankService);
    http = TestBed.inject(HttpTestingController);
  });
  afterEach(() => http.verify());

  it('asks a client only for its own accounts', () => {
    advisor = false;
    bank.accounts().subscribe();
    bank.operations('A1').subscribe();
    http.expectOne(`${API}/accounts/mine`);
    http.expectOne(`${API}/accounts/mine/A1/operations`);
  });

  it('gives an advisor every account', () => {
    advisor = true;
    bank.accounts().subscribe();
    http.expectOne(`${API}/accounts`);
  });

  it('creates or updates a customer', () => {
    bank.saveCustomer(null, 'Sara', 's@example.com').subscribe();
    bank.saveCustomer(4, 'Sara', 's@example.com').subscribe();
    expect(http.expectOne(`${API}/customers`).request.method).toBe('POST');
    expect(http.expectOne(`${API}/customers/4`).request.method).toBe('PUT');
  });
});

describe('errorText', () => {
  it('prefers the explanation of the server', () => {
    const error = new HttpErrorResponse({ status: 409, error: { detail: 'Insufficient balance' } });
    expect(errorText(error, 'Failed')).toBe('Insufficient balance');
    expect(errorText(new HttpErrorResponse({ status: 0 }), 'Failed')).toBe('Failed');
  });
});
