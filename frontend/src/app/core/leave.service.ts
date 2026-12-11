import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { API_URL } from './api.config';
import {
  ApplyLeavePayload,
  LeaveBalance,
  LeavePreview,
  LeaveQuery,
  LeaveRequestView,
  Page,
  PreviewParams,
  ManagerSummary,
  CarryForwardResult,
} from './models/leave.models';

@Injectable({ providedIn: 'root' })
export class LeaveService {
  private http = inject(HttpClient);

  getBalances(year?: number) {
    let params = new HttpParams();
    if (year) params = params.set('year', year);
    return this.http.get<LeaveBalance[]>(`${API_URL}/leaves/balance`, { params });
  }

  getMyLeaves(q: LeaveQuery) {
    return this.http.get<Page<LeaveRequestView>>(`${API_URL}/leaves/me`, {
      params: this.toParams(q),
    });
  }

  getTeamLeaves(q: LeaveQuery) {
    return this.http.get<Page<LeaveRequestView>>(`${API_URL}/manager/requests`, {
      params: this.toParams(q),
    });
  }

  getById(id: number) {
    return this.http.get<LeaveRequestView>(`${API_URL}/leaves/${id}`);
  }

  preview(p: PreviewParams) {
    const params = new HttpParams()
      .set('leaveType', p.leaveType)
      .set('startDate', p.startDate)
      .set('endDate', p.endDate)
      .set('dayPart', p.dayPart);
    return this.http.get<LeavePreview>(`${API_URL}/leaves/preview`, { params });
  }

  apply(payload: ApplyLeavePayload) {
    return this.http.post<LeaveRequestView>(`${API_URL}/leaves`, payload);
  }

  cancel(id: number) {
    return this.http.post<LeaveRequestView>(`${API_URL}/leaves/${id}/cancel`, {});
  }

  approve(id: number) {
    return this.http.post<LeaveRequestView>(`${API_URL}/manager/requests/${id}/approve`, {});
  }

  reject(id: number) {
    return this.http.post<LeaveRequestView>(`${API_URL}/manager/requests/${id}/reject`, {});
  }

  getManagerSummary() {
    return this.http.get<ManagerSummary>(`${API_URL}/manager/summary`);
  }

  runCarryForward(fromYear: number) {
    return this.http.post<CarryForwardResult>(`${API_URL}/manager/carry-forward`, null, {
      params: new HttpParams().set('fromYear', fromYear),
    });
  }

  private toParams(q: LeaveQuery): HttpParams {
    let params = new HttpParams().set('page', q.page).set('size', q.size).set('sort', q.sort);
    if (q.status) params = params.set('status', q.status);
    if (q.leaveType) params = params.set('leaveType', q.leaveType);
    if (q.search?.trim()) params = params.set('search', q.search.trim());
    return params;
  }
}
