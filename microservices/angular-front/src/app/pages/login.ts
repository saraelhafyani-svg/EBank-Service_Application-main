import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { Auth } from '../auth';

@Component({
  selector: 'app-login',
  imports: [FormsModule],
  template: `
    <div class="mx-auto" style="max-width: 360px">
      <h4 class="mb-3">Sign in</h4>
      <form (ngSubmit)="submit()">
        <input class="form-control mb-2" name="u" placeholder="Username" [(ngModel)]="username" required>
        <input class="form-control mb-2" name="p" type="password" placeholder="Password" [(ngModel)]="password" required>
        <button class="btn btn-primary w-100" [disabled]="busy()">Log in</button>
      </form>
      @if (error()) { <div class="alert alert-danger mt-3">{{ error() }}</div> }
      <p class="text-muted small mt-3">Demo users: client1, client2, advisor.</p>
    </div>`
})
export class Login {
  private auth = inject(Auth);
  private router = inject(Router);
  username = '';
  password = '';
  busy = signal(false);
  error = signal('');

  async submit() {
    this.busy.set(true);
    this.error.set('');
    try {
      await this.auth.login(this.username, this.password);
      this.router.navigate([this.auth.hasRole('ADVISOR') ? '/advisor' : '/credits']);
    } catch {
      this.error.set('Invalid username or password.');
    } finally {
      this.busy.set(false);
    }
  }
}
