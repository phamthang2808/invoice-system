export interface User {
  id: number;
  email: string;
  name: string;
  photoUrl?: string;
  createdAt: string;
  lastLogin?: string;
  active: boolean;
  role?: string;
}

export interface Company {
  id: number;
  code: string;
  name: string;
  phone?: string;
  email?: string;
  address?: string;
  active: boolean;
}

export interface DocumentType {
  id: number;
  code: string;
  name: string;
  description?: string;
  active: boolean;
}

export interface Document {
  id: number;
  companyId: number;
  companyName: string;
  documentTypeId: number;
  documentTypeName: string;
  userId: number;
  userEmail: string;
  fileName: string;
  fileUrl: string;
  fileSize: number;
  fileType: string;
  status: "pending" | "processing" | "completed" | "failed";
  uploadedAt: string;
  processedAt?: string;
  errorMessage?: string;
}

export interface DashboardStats {
  totalDocuments: number;
  pendingDocuments: number;
  completedDocuments: number;
  failedDocuments: number;
  totalCompanies: number;
  totalUsers: number;
  successRate: number;
}

export interface GoogleLoginResponse {
  clientId: string;
  credential: string;
}
