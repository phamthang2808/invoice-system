import { DocumentType } from "@/types";
import apiClient from "./apiClient";

export const documentTypeService = {
  getAllDocumentTypes: async (): Promise<DocumentType[]> => {
    const response = await apiClient.get("/document-types");
    return response.data.data || response.data;
  },

  getDocumentTypeById: async (id: number): Promise<DocumentType> => {
    const response = await apiClient.get(`/document-types/${id}`);
    return response.data.data || response.data;
  },

  getDocumentTypeByCode: async (code: string): Promise<DocumentType> => {
    const response = await apiClient.get(`/document-types/code/${code}`);
    return response.data.data || response.data;
  },
};
