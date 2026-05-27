import { Company } from "@/types";
import apiClient from "./apiClient";

export const companyService = {
  getAllCompanies: async (): Promise<Company[]> => {
    const response = await apiClient.get("/companies");
    return response.data.data || response.data;
  },

  getCompanyById: async (id: number): Promise<Company> => {
    const response = await apiClient.get(`/companies/${id}`);
    return response.data.data || response.data;
  },

  createCompany: async (company: Partial<Company>): Promise<Company> => {
    const response = await apiClient.post("/companies", company);
    return response.data.data || response.data;
  },

  updateCompany: async (
    id: number,
    company: Partial<Company>,
  ): Promise<Company> => {
    const response = await apiClient.put(`/companies/${id}`, company);
    return response.data.data || response.data;
  },

  deleteCompany: async (id: number): Promise<void> => {
    await apiClient.delete(`/companies/${id}`);
  },
};
