export type LeaveTypeCode = 'ANNUAL' | 'SICK' | 'UNPAID';
export type LeaveStatus = 'PENDING' | 'APPROVED' | 'REJECTED' | 'CANCELLED';
export type DayPart = 'FULL' | 'AM' | 'PM';

export interface LeaveRequestView {
  id: number;
  employeeNo: string;
  employeeName: string;
  managerName: string | null;
  leaveType: LeaveTypeCode;
  startDate: string;
  endDate: string;
  dayPart: DayPart;
  days: number;
  reason: string | null;
  status: LeaveStatus;
  decidedBy: string | null;
  decidedAt: string | null;
  createdAt: string;
}

export interface LeaveBalance {
  leaveType: LeaveTypeCode;
  year: number;
  unlimited: boolean;
  totalDays: number | null;
  carriedForwardDays: number | null;
  usedDays: number;
  remainingDays: number | null;
}

export interface Page<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface LeaveQuery {
  status?: LeaveStatus | '';
  leaveType?: LeaveTypeCode | '';
  search?: string;
  page: number;
  size: number;
  sort: string;
}

export interface ApplyLeavePayload {
  leaveTypeCode: LeaveTypeCode;
  startDate: string;
  endDate: string;
  dayPart: DayPart;
  reason: string;
}

export interface LeavePreview {
  days: number;
  remainingAfter: number | null;
  unlimited: boolean;
  sufficient: boolean;
}

export interface PreviewParams {
  leaveType: LeaveTypeCode;
  startDate: string;
  endDate: string;
  dayPart: DayPart;
}

export interface ManagerSummary {
  pendingReview: number;
  approvedThisMonth: number;
  onLeaveToday: number;
}

export interface CarryForwardResult {
  employeesProcessed: number;
}
