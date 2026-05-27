import { DashboardStats, Document } from "@/types";
import apiClient from "./apiClient";

export const documentService = {
  uploadDocument: async (
    file: File,
    companyId: number,
    documentTypeId: number,
  ) => {
    const formData = new FormData();
    formData.append("file", file);
    formData.append("companyId", companyId.toString());
    formData.append("documentTypeId", documentTypeId.toString());

    const response = await apiClient.post("/documents/upload", formData, {
      headers: {
        "Content-Type": "multipart/form-data",
      },
    });
    return response.data.data || response.data;
  },

  getAllDocuments: async (): Promise<Document[]> => {
    const response = await apiClient.get("/documents");
    return response.data.data || response.data || [];
  },

  getDocumentById: async (id: number): Promise<Document> => {
    const response = await apiClient.get(`/documents/${id}`);
    return response.data.data || response.data;
  },

  getDocumentsByCompany: async (companyId: number): Promise<Document[]> => {
    const response = await apiClient.get(`/documents/company/${companyId}`);
    return response.data.data || response.data;
  },

  deleteDocument: async (id: number): Promise<void> => {
    await apiClient.delete(`/documents/${id}`);
  },
};

export const dashboardService = {
  getDashboardStats: async (): Promise<DashboardStats> => {
    const response = await apiClient.get("/dashboard/stats");
    return response.data.data || response.data;
  },
};

export const documentTypeService = {
  getAllDocumentTypes: async () => {
    const response = await apiClient.get("/document-types");
    return response.data;
  },
};
