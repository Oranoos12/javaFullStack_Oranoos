import { Component, inject } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router } from '@angular/router';
import { Role } from '../../models/user';
import { AuthService } from '../../services/auth.service';
import { OrderStore } from '../../stores/order.store';

@Component({
  selector: 'app-login',
  imports: [ReactiveFormsModule],
  templateUrl: './login.html'
})
export class Login {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly orderStore = inject(OrderStore);
  private readonly fb = inject(FormBuilder);

  protected readonly roles: Role[] = ['KLANT', 'MEDEWERKER', 'CHAUFFEUR'];

  protected readonly form = this.fb.nonNullable.group({
    username: ['', [Validators.required, Validators.minLength(2)]],
    role: ['KLANT' as Role, Validators.required]
  });

  protected onSubmit(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    const value = this.form.getRawValue();
    this.orderStore.reset();
    this.auth.login(value.username, value.role);
    this.router.navigateByUrl('/');
  }
}
