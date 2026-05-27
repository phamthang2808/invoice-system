import AdminPage from "@/pages/AdminPage";
import DashboardPage from "@/pages/DashboardPage";
import DocumentsPage from "@/pages/DocumentsPage";
import LoginPage from "@/pages/LoginPage";
import OcrResultsPage from "@/pages/OcrResultsPage";
import UploadPage from "@/pages/UploadPage";
import { useAuthStore } from "@/services/authStore";
import React from "react";
import { BrowserRouter, Navigate, Route, Routes } from "react-router-dom";

const App: React.FC = () => {
  const { isAuthenticated } = useAuthStore();

  return (
    <BrowserRouter>
      <Routes>
        <Route path="/login" element={<LoginPage />} />
        {isAuthenticated ? (
          <>
            <Route path="/dashboard" element={<DashboardPage />} />
            <Route path="/admin" element={<AdminPage />} />
            <Route path="/upload" element={<UploadPage />} />
            <Route path="/documents" element={<DocumentsPage />} />
            {/* /ocr/result/:resultId  → xem theo OCR result ID */}
            <Route path="/ocr/result/:resultId" element={<OcrResultsPage />} />
            {/* /ocr/document/:documentId → xem theo document ID (load latest) */}
            <Route path="/ocr/document/:documentId" element={<OcrResultsPage />} />
            {/* legacy compat */}
            <Route path="/ocr/results/:resultId" element={<OcrResultsPage />} />
            <Route path="/" element={<Navigate to="/dashboard" />} />
          </>
        ) : (
          <Route path="*" element={<Navigate to="/login" />} />
        )}
      </Routes>
    </BrowserRouter>
  );
};

export default App;
