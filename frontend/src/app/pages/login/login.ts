import { Component, inject, signal } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router } from '@angular/router';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { AuthService } from '../../core/auth.service';

@Component({
  imports: [
    ReactiveFormsModule,
    MatButtonModule,
    MatFormFieldModule,
    MatIconModule,
    MatInputModule,
  ],
  selector: 'app-login',
  styleUrl: './login.css',
  templateUrl: './login.html',
})
export class Login {
  private fb = inject(FormBuilder);
    private auth = inject(AuthService);
    private router = inject(Router);

    form = this.fb.nonNullable.group({
      email: ['', [Validators.required, Validators.email]],
      password: ['', Validators.required],
    });

    hidePassword = signal(true);
    loading = signal(false);
    errorMessage = signal<string | null>(null);

    submit() {
      if (this.form.invalid) {
        this.form.markAllAsTouched();
        return;
      }
      this.loading.set(true);
      this.errorMessage.set(null);

      this.auth.login(this.form.getRawValue()).subscribe({
        next: () => this.router.navigate([this.auth.homeUrl()]),
        error: (err: HttpErrorResponse) => {
          this.loading.set(false);
          this.errorMessage.set(
            err.status === 401
              ? 'Incorrect email or password.'
              : 'Cannot reach the server. Please try again.',
          );
        },
      });
    }
}
