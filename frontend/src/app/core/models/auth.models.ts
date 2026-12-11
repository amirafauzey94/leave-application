export type Role = 'STAFF' | 'MANAGER';

export interface LoginRequest {
  email: string;
  password: string;
}

export interface UserInfo {
  id: number;
  employeeNo: string;
  name: string;
  email: string;
  role: Role;
  jobTitle: string | null;
}

export interface LoginResponse {
  token: string;
  tokenType: string;
  expiresAt: string;
  user: UserInfo;
}
