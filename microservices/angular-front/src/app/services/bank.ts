import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Observable } from 'rxjs';
import { Auth } from '../auth';
import { API } from '../config';
import { Account, Customer, Operation } from '../model/account.model';

/** Customers and accounts. A client only reaches its own accounts, an advisor reaches all of them. */
@Injectable({ providedIn: 'root' })
export class BankService {
  private http = inject(HttpClient);
  private auth = inject(Auth);

  private get accountsUrl(): string {
    return this.auth.hasRole('ADVISOR') ? `${API}/accounts` : `${API}/accounts/mine`;
  }

  accounts(): Observable<Account[]> { return this.http.get<Account[]>(this.accountsUrl); }

  operations(id: string): Observable<Operation[]> {
    return this.http.get<Operation[]>(`${this.accountsUrl}/${id}/operations`);
  }

  openAccount(type: string, initialBalance: number, customerId: number): Observable<Account> {
    return this.http.post<Account>(`${API}/accounts`, { type, initialBalance, customerId });
  }

  move(id: string, kind: 'deposit' | 'withdraw', amount: number, description: string): Observable<Operation> {
    return this.http.post<Operation>(`${API}/accounts/${id}/${kind}`, { amount, description });
  }

  transfer(from: string, to: string, amount: number, description: string): Observable<void> {
    return this.http.post<void>(`${API}/accounts/transfer`, { from, to, amount, description });
  }

  customers(): Observable<Customer[]> { return this.http.get<Customer[]>(`${API}/customers`); }

  saveCustomer(id: number | null, name: string, email: string): Observable<Customer> {
    return id === null
      ? this.http.post<Customer>(`${API}/customers`, { name, email })
      : this.http.put<Customer>(`${API}/customers/${id}`, { name, email });
  }

  deleteCustomer(id: number): Observable<void> { return this.http.delete<void>(`${API}/customers/${id}`); }
}

/** The services answer with RFC 9457 problem details: show their explanation when there is one. */
export function errorText(error: unknown, fallback: string): string {
  const detail = error instanceof HttpErrorResponse ? error.error?.detail : undefined;
  return typeof detail === 'string' && detail ? detail : fallback;
}
