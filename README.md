# Invoice System - Setup & Quick Start Guide

## 📋 Project Structure

```
dx-platform/
├── java/
│   └── invoice-system-api/          # Backend (Spring Boot)
│       ├── src/main/java/...        # Java source code
│       ├── src/main/resources/      # Config files
│       └── pom.xml                  # Maven config
│
├── react/
│   └── invoice-system-web/          # Frontend (React)
│       ├── src/                     # React source
│       ├── package.json             # NPM config
│       └── vite.config.ts           # Vite config
│
└── docker-compose.yml               # MySQL + MongoDB
```

---

## 🚀 Quick Start

### **Step 1: Start Databases**

```bash
docker-compose up -d
```

Verify databases are running:

- MySQL: http://localhost:3306
- MongoDB: http://localhost:27017

---

### **Step 2: Backend Setup (Spring Boot)**

```bash
cd java/invoice-system-api
mvn clean install
mvn spring-boot:run
```

Backend runs at: `http://localhost:8080`
API Docs: `http://localhost:8080/api/swagger-ui.html`

### **Step 3: Frontend Setup (React)**

```bash
cd react/invoice-system-web
npm install
npm run dev
```

Frontend runs at: `http://localhost:5173`

---

## 🔑 Configuration

### **Backend (.env.example / application.yml)**

Update `java/invoice-system-api/src/main/resources/application.yml` or copy `java/invoice-system-api/.env.example` to `.env` and fill in your keys:

```yaml
spring:
  datasource:
    url: jdbc:mysql://localhost:3306/invoice_db
    username: root
    password: root

  data:
    mongodb:
      uri: mongodb://root:root@localhost:27017/invoice_logs_db

app:
  openai:
    api-key: ${OPENAI_API_KEY} 
  oauth2:
    google:
      client-id: ${GOOGLE_CLIENT_ID}
      client-secret: ${GOOGLE_CLIENT_SECRET}
```

### **Frontend (.env.local)**

Create `react/invoice-system-web/.env.local` and add:

```
VITE_API_URL=http://localhost:8080/api
VITE_GOOGLE_CLIENT_ID=your-google-client-id
```

---

## 📚 API Endpoints

### **Auth**

- `POST /api/auth/google-login` - Google login
- `GET /api/auth/profile` - Get current user profile

### **Companies**

- `GET /api/companies` - List all companies
- `POST /api/companies` - Create company
- `GET /api/companies/{id}` - Get company detail
- `PUT /api/companies/{id}` - Update company
- `DELETE /api/companies/{id}` - Delete company

---

## 📝 Default Database Credentials

**MySQL:**

- Host: localhost:3306
- Username: root
- Password: root
- Database: invoice_db

**MongoDB:**

- Host: localhost:27017
- Username: root
- Password: root
- Database: invoice_logs_db

---

## 🔧 Useful Commands

### Backend

```bash
# Build
mvn clean install

# Run
mvn spring-boot:run

# Tests
mvn test
```

### Frontend

```bash
# Install dependencies
npm install

# Dev server
npm run dev

# Build
npm run build

# Preview
npm run preview
```

### Docker

```bash
# Start
docker-compose up -d

# Stop
docker-compose down

# View logs
docker-compose logs -f
```

---

## 📦 Tech Stack

| Layer    | Technology                                 |
| -------- | ------------------------------------------ |
| Frontend | React 18 + TypeScript + Vite + Material-UI |
| Backend  | Spring Boot 3 + JPA + Spring Security      |
| Database | MySQL + MongoDB                            |
| Auth     | Google OAuth2                              |
| APIs     | OpenAI Vision (gpt-4o-mini)                |

---

## 🎯 Current Features (Completed)

✅ **Authentication & Users**
- Google SSO Login
- User Profile & Session Management

✅ **Core Management**
- Company & Document Type Management
- File Upload API & Document List (Frontend)
- Audit Logs (MongoDB)

✅ **Advanced OCR Capabilities 🌟**
- **AI OCR Integration**: Automatically extract invoices using OpenAI Vision
- **PDF Support**: Auto-convert PDF to Image natively via Apache PDFBox
- **Logic Validation**: Auto-calculate Subtotal + VAT to catch AI hallucinations
- **Batch Processing**: Upload and process 10-20 files sequentially
- **Excel Export**: Export extraction history and results to Excel
- **Human-in-the-loop**: Edit fields with auto-save to Database (MongoDB)

---

## 📅 Next Steps

1. Dashboard Statistics & Charts
2. Chrome Extension (Optional)

---

## 🐛 Troubleshooting

### Databases not connecting?

```bash
# Check running containers
docker ps

# View logs
docker-compose logs mysql
docker-compose logs mongodb

# Restart
docker-compose restart
```

### Port already in use?

```bash
# Kill process on port 8080
lsof -i :8080
kill -9 <PID>

# Kill process on port 5173
lsof -i :5173
kill -9 <PID>
```

---

## 📧 Support

For issues or questions, contact the development team.

Good luck! 🚀
# invoice-system
