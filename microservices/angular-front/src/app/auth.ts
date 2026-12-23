import { Injectable, computed, signal } from '@angular/core';
import { HttpClient, HttpHeaders } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';
import { KEYCLOAK_TOKEN } from './config';

interface TokenResponse { access_token: string; }

@Injectable({ providedIn: 'root' })
export class Auth {
  private readonly token = signal<string | null>(this.read());
  readonly claims = computed(() => this.decode(this.token()));
  readonly loggedIn = computed(() => {
    const c = this.claims();
    return !!c && c.exp * 1000 > Date.now();
  });
  readonly username = computed(() => this.claims()?.preferred_username ?? '');
  readonly roles = computed<string[]>(() => this.claims()?.realm_access?.roles ?? []);

  constructor(private http: HttpClient) {}

  get accessToken(): string | null { return this.loggedIn() ? this.token() : null; }
  hasRole(role: string): boolean { return this.roles().includes(role); }

  async login(username: string, password: string): Promise<void> {
    const body = new URLSearchParams({
      grant_type: 'password', client_id: 'ebank-angular', username, password
    });
    const res = await firstValueFrom(this.http.post<TokenResponse>(KEYCLOAK_TOKEN, body.toString(),
      { headers: new HttpHeaders({ 'Content-Type': 'application/x-www-form-urlencoded' }) }));
    this.token.set(res.access_token);
    try { sessionStorage.setItem('token', res.access_token); } catch { /* storage unavailable */ }
  }

  logout(): void {
    this.token.set(null);
    try { sessionStorage.removeItem('token'); } catch { /* storage unavailable */ }
  }

  private read(): string | null {
    try { return sessionStorage.getItem('token'); } catch { return null; }
  }

  private decode(token: string | null): any {
    if (!token) return null;
    try {
      const payload = token.split('.')[1].replace(/-/g, '+').replace(/_/g, '/');
      return JSON.parse(atob(payload));
    } catch { return null; }
  }
}
