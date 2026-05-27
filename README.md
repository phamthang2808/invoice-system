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

### **Backend (.env / application.yml)**

Update `src/main/resources/application.yml`:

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
    api-key: ${OPENAI_API_KEY} # Set your OpenAI key
  oauth2:
    google:
      client-id: ${GOOGLE_CLIENT_ID}
      client-secret: ${GOOGLE_CLIENT_SECRET}
```

### **Frontend (.env.local)**

Update `src/.env.local`:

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
| APIs     | OpenAI, Google Vision                      |

---

## 🎯 Current Features (Phase 1)

✅ Google SSO Login
✅ Company Management
✅ User Profile
✅ Basic Dashboard
✅ Upload Page (UI only)
✅ Document Type Selection

---

## 📅 Next Steps

1. ✅ File Upload API (Backend)
2. Document List Page (Frontend)
3. Audit Logs (MongoDB)
4. Dashboard Statistics
5. Document Status Tracking
6. OCR Integration (Phase 2)
7. Chrome Extension (Phase 2)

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
