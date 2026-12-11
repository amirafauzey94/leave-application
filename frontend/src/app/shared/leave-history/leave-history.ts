import { Component, DestroyRef, OnInit, computed, inject, input, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormControl, ReactiveFormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatPaginatorModule, PageEvent } from '@angular/material/paginator';
import { Subject, catchError, debounceTime, distinctUntilChanged, merge, of, startWith, switchMap, tap } from 'rxjs';
import { LeaveService } from '../../core/leave.service';
import {
  LeaveQuery,
  LeaveRequestView,
  LeaveStatus,
  LeaveTypeCode,
} from '../../core/models/leave.models';

@Component({
  selector: 'app-leave-history',
  imports: [DatePipe, ReactiveFormsModule, RouterLink, MatButtonModule, MatIconModule, MatPaginatorModule],
  templateUrl: './leave-history.html',
  styleUrl: './leave-history.css',
})
export class LeaveHistory implements OnInit {
  private leaves = inject(LeaveService);
  private router = inject(Router);
  private destroyRef = inject(DestroyRef);

  scope = input.required<'mine' | 'team'>();
  title = input.required<string>();
  showApply = input(false);
  applyLabel = input('Apply Leave');
  initialStatus = input<LeaveStatus | ''>('');

  headingId = computed(() => `history-title-${this.scope()}`);
  searchPlaceholder = computed(() =>
    this.scope() === 'team' ? 'Search name or reason...' : 'Search leave...',
  );
  emptyText = computed(() =>
    this.scope() === 'team' ? 'No team requests found.' : 'No leave requests found.',
  );
  hint = computed(() =>
    this.scope() === 'team'
      ? 'Click any request to view its details. Pending requests can be approved or rejected there.'
      : 'Click any row to view full details or cancel pending leave requests.',
  );

  typeLabel: Record<LeaveTypeCode, string> = {
    ANNUAL: 'Annual Leave',
    SICK: 'Sick Leave',
    UNPAID: 'Unpaid Leave',
  };
  statusLabel: Record<LeaveStatus, string> = {
    PENDING: 'Pending',
    APPROVED: 'Approved',
    REJECTED: 'Rejected',
    CANCELLED: 'Cancelled',
  };

  rows = signal<LeaveRequestView[]>([]);
  total = signal(0);
  loading = signal(false);
  errorMessage = signal<string | null>(null);

  search = new FormControl('', { nonNullable: true });
  leaveType = new FormControl<LeaveTypeCode | ''>('', { nonNullable: true });
  status = new FormControl<LeaveStatus | ''>('', { nonNullable: true });
  page = signal(0);
  size = signal(10);
  sortDir = signal<'asc' | 'desc'>('desc');

  private reload$ = new Subject<void>();

  ngOnInit() {
    this.status.setValue(this.initialStatus(), { emitEvent: false });

    this.reload$
      .pipe(
        startWith(undefined),
        tap(() => {
          this.loading.set(true);
          this.errorMessage.set(null);
        }),
        switchMap(() => {
          const q = this.query();
          const request$ =
            this.scope() === 'team' ? this.leaves.getTeamLeaves(q) : this.leaves.getMyLeaves(q);
          return request$.pipe(
            catchError(() => {
              this.errorMessage.set('Could not load the list. Please try again.');
              return of(null);
            }),
          );
        }),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe((p) => {
        this.loading.set(false);
        if (p) {
          this.rows.set(p.content);
          this.total.set(p.totalElements);
        }
      });

    merge(
      this.leaveType.valueChanges,
      this.status.valueChanges,
      this.search.valueChanges.pipe(debounceTime(300), distinctUntilChanged()),
    )
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe(() => {
        this.page.set(0);
        this.reload$.next();
      });
  }

  private query(): LeaveQuery {
    return {
      status: this.status.value,
      leaveType: this.leaveType.value,
      search: this.search.value,
      page: this.page(),
      size: this.size(),
      sort: `startDate,${this.sortDir()}`,
    };
  }

  onPage(e: PageEvent) {
    this.page.set(e.pageIndex);
    this.size.set(e.pageSize);
    this.reload$.next();
  }

  toggleSort() {
    this.sortDir.set(this.sortDir() === 'desc' ? 'asc' : 'desc');
    this.page.set(0);
    this.reload$.next();
  }

  duration(r: LeaveRequestView): string {
    const unit = r.days <= 1 ? 'Day' : 'Days';
    const part = r.dayPart === 'FULL' ? '' : ` (${r.dayPart})`;
    return `${r.days.toFixed(1)} ${unit}${part}`;
  }

  view(r: LeaveRequestView) {
    this.router.navigate(['/leaves', r.id]);
  }
}
