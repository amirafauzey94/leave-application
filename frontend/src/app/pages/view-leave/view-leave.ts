import { Component, inject, signal } from '@angular/core';
import { DatePipe, UpperCasePipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatIconModule } from '@angular/material/icon';
import { Observable, switchMap } from 'rxjs';
import { AuthService } from '../../core/auth.service';
import { LeaveService } from '../../core/leave.service';
import { LeaveRequestView, LeaveStatus, LeaveTypeCode } from '../../core/models/leave.models';
import { AppHeader } from '../../shared/app-header/app-header';
import { ConfirmDialog, ConfirmDialogData } from '../../shared/confirm-dialog/confirm-dialog';
import { MessageDialog } from '../../shared/message-dialog/message-dialog';

@Component({
  imports: [DatePipe, UpperCasePipe, RouterLink, MatButtonModule, MatIconModule, AppHeader],
  selector: 'app-view-leave',
  styleUrl: './view-leave.css',
  templateUrl: './view-leave.html',
})
export class ViewLeave {
  auth = inject(AuthService);
  private route = inject(ActivatedRoute);
  private leaves = inject(LeaveService);
  private dialog = inject(MatDialog);

  private id = Number(this.route.snapshot.paramMap.get('id'));
  today = new Date().toLocaleDateString('en-CA');

  typeLabel: Record<LeaveTypeCode, string> = {
    ANNUAL: 'Annual Leave',
    SICK: 'Sick Leave',
    UNPAID: 'Unpaid Leave',
  };
  statusLabel: Record<LeaveStatus, string> = {
    PENDING: 'Pending Approval',
    APPROVED: 'Approved',
    REJECTED: 'Rejected',
    CANCELLED: 'Cancelled',
  };

  leave = signal<LeaveRequestView | null>(null);
  loading = signal(true);
  errorMessage = signal<string | null>(null);
  busy = signal(false);

  constructor() {
    this.leaves.getById(this.id).subscribe({
      next: (l) => {
        this.leave.set(l);
        this.loading.set(false);
      },
      error: (e: HttpErrorResponse) => {
        this.loading.set(false);
        this.errorMessage.set(
          e.status === 404
            ? 'This leave request was not found, or you do not have access to it.'
            : 'Could not load the leave request. Please try again.',
        );
      },
    });
  }

  isOwner(l: LeaveRequestView): boolean {
    return l.employeeNo === this.auth.user()?.employeeNo;
  }

  canCancel(l: LeaveRequestView): boolean {
    return (
      this.isOwner(l) &&
      (l.status === 'PENDING' || (l.status === 'APPROVED' && l.startDate > this.today))
    );
  }

  canDecide(l: LeaveRequestView): boolean {
    return !this.isOwner(l) && this.auth.isManager() && l.status === 'PENDING';
  }

  autoApproved(l: LeaveRequestView): boolean {
    return !l.managerName && l.decidedBy === l.employeeName;
  }

  duration(l: LeaveRequestView): string {
    const unit = l.days <= 1 ? 'Day' : 'Days';
    const part =
      l.dayPart === 'FULL' ? 'Full Day' : l.dayPart === 'AM' ? 'Half Day - Morning' : 'Half Day - Afternoon';
    return `${l.days.toFixed(1)} ${unit} (${part})`;
  }

  note(l: LeaveRequestView): string | null {
    const type = this.typeLabel[l.leaveType];
    const days = l.days.toFixed(1);
    const returned =
      l.leaveType === 'UNPAID'
        ? 'it will no longer count.'
        : `${days} days will be returned to your ${type} balance.`;

    if (this.isOwner(l) && l.status === 'PENDING') {
      return `You can cancel this request before it is decided. Once cancelled, ${returned}`;
    }
    if (this.isOwner(l) && l.status === 'APPROVED') {
      return l.startDate > this.today
        ? `This leave is approved. You can still cancel it before the start date, and ${returned}`
        : 'Approved leave that has already started cannot be cancelled.';
    }
    if (this.canDecide(l)) {
      return `Approve or reject this request from ${l.employeeName}. A rejected request does not use any leave balance.`;
    }
    return null;
  }

  cancel() {
    this.ask(
      {
        title: 'Cancel this leave request?',
        message: 'This cannot be undone. You would need to apply again.',
        confirmLabel: 'Yes, cancel request',
      },
      () =>
        this.run(this.leaves.cancel(this.id), 'Leave request cancelled', (l) =>
          l.leaveType === 'UNPAID'
            ? 'Your Unpaid Leave request has been cancelled.'
            : `Your ${this.typeLabel[l.leaveType]} request has been cancelled. ${l.days.toFixed(1)} days have been returned to your balance.`,
        ),
    );
  }

  approve() {
    this.run(
      this.leaves.approve(this.id),
      'Leave request approved',
      (l) => `You approved the ${this.typeLabel[l.leaveType]} request from ${l.employeeName}.`,
    );
  }

  reject() {
    this.ask(
      {
        title: 'Reject this leave request?',
        message: 'The employee will see the request as Rejected.',
        confirmLabel: 'Yes, reject',
      },
      () =>
        this.run(
          this.leaves.reject(this.id),
          'Leave request rejected',
          (l) => `You rejected the ${this.typeLabel[l.leaveType]} request from ${l.employeeName}.`,
        ),
    );
  }

  private ask(data: ConfirmDialogData, onYes: () => void) {
    this.dialog
      .open(ConfirmDialog, { data })
      .afterClosed()
      .subscribe((ok) => {
        if (ok) onYes();
      });
  }

  private run(
    action$: Observable<unknown>,
    doneTitle: string,
    doneMessage: (l: LeaveRequestView) => string,
  ) {
    this.busy.set(true);
    action$.pipe(switchMap(() => this.leaves.getById(this.id))).subscribe({
      next: (l) => {
        this.leave.set(l);
        this.busy.set(false);
        this.dialog.open(MessageDialog, {
          data: { variant: 'success', title: doneTitle, message: doneMessage(l) },
        });
      },
      error: (e: HttpErrorResponse) => {
        this.busy.set(false);
        this.dialog.open(MessageDialog, {
          data: {
            title: 'Action failed',
            message: e.error?.message ?? 'Something went wrong. Please try again.',
          },
        });
      },
    });
  }
}
