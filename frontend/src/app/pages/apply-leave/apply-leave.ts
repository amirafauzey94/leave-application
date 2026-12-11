import { Component, inject, signal } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { MatButtonModule } from '@angular/material/button';
import { MatButtonToggleModule } from '@angular/material/button-toggle';
import { MatDialog } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { catchError, debounceTime, distinctUntilChanged, map, of, startWith, switchMap, tap } from 'rxjs';
import { AuthService } from '../../core/auth.service';
import { LeaveService } from '../../core/leave.service';
import { LeaveBalance, LeavePreview, LeaveTypeCode, PreviewParams } from '../../core/models/leave.models';
import { AppHeader } from '../../shared/app-header/app-header';
import { ConfirmDialog } from '../../shared/confirm-dialog/confirm-dialog';
import { MessageDialog } from '../../shared/message-dialog/message-dialog';

@Component({
  imports: [
    ReactiveFormsModule,
    RouterLink,
    MatButtonModule,
    MatButtonToggleModule,
    MatFormFieldModule,
    MatIconModule,
    MatInputModule,
    AppHeader,
  ],
  selector: 'app-apply-leave',
  styleUrl: './apply-leave.css',
  templateUrl: './apply-leave.html',
})
export class ApplyLeave {
  auth = inject(AuthService);
  private fb = inject(FormBuilder);
  private leaves = inject(LeaveService);
  private router = inject(Router);
  private dialog = inject(MatDialog);

  types: { code: LeaveTypeCode; label: string; icon: string }[] = [
    { code: 'ANNUAL', label: 'Annual Leave', icon: 'event_available' },
    { code: 'SICK', label: 'Sick Leave', icon: 'medical_services' },
    { code: 'UNPAID', label: 'Unpaid Leave', icon: 'hourglass_empty' },
  ];

  today = new Date().toLocaleDateString('en-CA');

  form = this.fb.nonNullable.group({
    leaveType: ['ANNUAL' as LeaveTypeCode, Validators.required],
    duration: ['FULL' as 'FULL' | 'HALF'],
    halfPart: ['AM' as 'AM' | 'PM'],
    startDate: ['', Validators.required],
    endDate: ['', Validators.required],
    reason: ['', [Validators.required, Validators.maxLength(255)]],
  });

  balances = signal<LeaveBalance[]>([]);
  preview = signal<LeavePreview | null>(null);
  previewError = signal<string | null>(null);
  submitting = signal(false);

  constructor() {
    this.leaves.getBalances().subscribe((b) => this.balances.set(b));
    const f = this.form.controls;

    f.duration.valueChanges.pipe(takeUntilDestroyed()).subscribe((d) => {
      if (d === 'HALF') {
        f.endDate.setValue(f.startDate.value);
        f.endDate.disable();
      } else {
        f.endDate.enable();
      }
    });

    f.startDate.valueChanges.pipe(takeUntilDestroyed()).subscribe((s) => {
      if (f.duration.value === 'HALF' || !f.endDate.value || f.endDate.value < s) {
        f.endDate.setValue(s);
      }
    });

    this.form.valueChanges
      .pipe(
        startWith(null),
        debounceTime(150),
        map(() => this.previewParams()),
        distinctUntilChanged((a, b) => JSON.stringify(a) === JSON.stringify(b)),
        tap(() => {
          this.preview.set(null);
          this.previewError.set(null);
        }),
        switchMap((p) =>
          p
            ? this.leaves.preview(p).pipe(
                catchError((err: HttpErrorResponse) => {
                  this.previewError.set(err.error?.message ?? 'Could not calculate the leave days.');
                  return of(null);
                }),
              )
            : of(null),
        ),
        takeUntilDestroyed(),
      )
      .subscribe((p) => this.preview.set(p));
  }

  private previewParams(): PreviewParams | null {
    const v = this.form.getRawValue();
    if (!v.startDate || !v.endDate || v.endDate < v.startDate) return null;
    return {
      leaveType: v.leaveType,
      startDate: v.startDate,
      endDate: v.endDate,
      dayPart: v.duration === 'HALF' ? v.halfPart : 'FULL',
    };
  }

  balanceText(code: LeaveTypeCode): string {
    const b = this.balances().find((x) => x.leaveType === code);
    if (!b) return '';
    return b.unlimited ? 'Unpaid' : `Balance: ${b.remainingDays} days`;
  }

  typeLabel(): string {
    return this.types.find((t) => t.code === this.form.controls.leaveType.value)?.label ?? '';
  }

  canSubmit(): boolean {
    const p = this.preview();
    return this.form.valid && !this.submitting() && !!p && p.days > 0 && p.sufficient;
  }

  private formatDate(iso: string): string {
    return new Date(iso + 'T00:00:00').toLocaleDateString('en-GB', {
      day: '2-digit',
      month: 'short',
      year: 'numeric',
    });
  }

  private period(start: string, end: string): string {
    return start === end
      ? this.formatDate(start)
      : `${this.formatDate(start)} to ${this.formatDate(end)}`;
  }

  submit() {
    if (!this.canSubmit()) {
      this.form.markAllAsTouched();
      return;
    }
    const v = this.form.getRawValue();
    const days = this.preview()?.days ?? 0;

    this.dialog
      .open(ConfirmDialog, {
        data: {
          title: 'Submit this leave application?',
          message: `${this.typeLabel()}: ${this.period(v.startDate, v.endDate)} (${days} working day${days === 1 ? '' : 's'}).`,
          confirmLabel: 'Submit',
        },
      })
      .afterClosed()
      .subscribe((ok) => {
        if (ok) this.send();
      });
  }

  private send() {
    const v = this.form.getRawValue();
    this.submitting.set(true);

    this.leaves
      .apply({
        leaveTypeCode: v.leaveType,
        startDate: v.startDate,
        endDate: v.endDate,
        dayPart: v.duration === 'HALF' ? v.halfPart : 'FULL',
        reason: v.reason.trim(),
      })
      .subscribe({
        next: (created) => {
          const outcome =
            created.status === 'APPROVED' ? 'approved' : 'submitted and is waiting for approval';

          this.dialog
            .open(MessageDialog, {
              disableClose: true,
              data: {
                variant: 'success',
                title: 'Leave application submitted',
                message: `Your ${this.typeLabel()} request for ${this.period(v.startDate, v.endDate)} (${created.days} day${created.days === 1 ? '' : 's'}) has been ${outcome}.`,
              },
            })
            .afterClosed()
            .subscribe(() => this.router.navigate([this.auth.homeUrl()]));
        },
        error: (err: HttpErrorResponse) => {
          this.submitting.set(false);
          this.dialog.open(MessageDialog, {
            data: {
              title: 'Cannot submit leave application',
              message:
                err.error?.message ?? 'Could not submit your application. Please try again.',
            },
          });
        },
      });
  }
}
