\# ReLink – Smart Donation \& Resource Distribution Platform



\*\*Hackathon Project: Amazon Night Out\*\*



\## 1. Project Overview



ReLink is a smart donation and resource distribution platform that connects donors, NGOs, and volunteers through a centralized digital system.



The platform aims to make resource donation more organized, transparent, and efficient by connecting available donations with people and organizations that need them.



\## 2. Problem Statement



Donations are often distributed through disconnected channels. NGOs may struggle to find available resources, while donors may not know where their contributions are most needed.



This creates challenges such as:

\- Mismatch between available donations and actual needs.

\- Difficulty tracking donated resources.

\- Inefficient resource allocation.

\- Limited visibility into donation availability.



\## 3. Our Solution



ReLink addresses these challenges through a centralized platform that:



\- Allows donors to register and contribute resources.

\- Enables NGOs to create resource requests.

\- Identifies potential matches between donations and requests.

\- Recommends suitable donations based on category and location.

\- Manages resource allocation and quantity tracking.



\## 4. Key Features



\### User Authentication

\- User registration and login.

\- JWT-based authentication.

\- Role-based access control.



\### Multiple User Roles

\- DONOR

\- NGO

\- VOLUNTEER

\- ADMIN



\### Donation Management

\- Create donations.

\- Specify resource category, quantity, and location.

\- View personal donations.



\### Resource Request Management

\- Create resource requests.

\- Specify required resources and quantities.

\- Track request fulfilment.



\### Smart Matching Engine

\- Matches donations with resource requests.

\- Considers category and location.

\- Calculates match recommendations and scores.

\- Supports partially fulfilled requests.



\### Allocation Management

\- Reserve resources for requests.

\- Manage allocation statuses.

\- Restore reserved quantities when allocations are cancelled.

\- Prevent duplicate quantity restoration.



\## 5. Resource Categories



\- Winter Clothing

\- Blankets

\- Food \& Essentials

\- Books \& Education



\## 6. Technology Stack



\*\*Backend\*\*

\- Java 21

\- Spring Boot

\- Spring Security

\- Spring Data JPA

\- Hibernate

\- JWT Authentication

\- Maven



\*\*Frontend\*\*

\- React

\- Vite

\- JavaScript

\- Axios

\- React Router

\- CSS

\- Lucide Icons



\*\*Database and Testing\*\*

\- MySQL

\- H2 Database for automated tests



\## 7. System Architecture



ReLink follows a three-layer architecture:



1\. \*\*Frontend:\*\* React interface for users to interact with the platform.

2\. \*\*Backend:\*\* Spring Boot REST APIs handle authentication, business logic, matching, and allocations.

3\. \*\*Database:\*\* MySQL stores users, donations, requests, and allocation information.



The frontend communicates with the backend through REST APIs.



\## 8. Project Structure



```text

ReLink/

├── backend/

│   ├── src/

│   ├── pom.xml

│   └── mvnw.cmd

├── frontend/

│   ├── src/

│   ├── public/

│   └── package.json

├── docs/

├── README.md

└── .gitignore

```



\## 9. Run the Project Locally



\### Prerequisites

\- Java 21

\- Node.js and npm

\- MySQL

\- Git



\### Backend Setup



Configure your MySQL database and environment variables:



\- `DB\_PASSWORD`

\- `JWT\_SECRET`



Then run in PowerShell:



```powershell

cd backend

.\\mvnw.cmd spring-boot:run

```



Backend URL: `http://localhost:8080`



\### Frontend Setup



Open another terminal:



```powershell

cd frontend

npm install

npm run dev

```



Frontend URL: `http://localhost:5173`



\## 10. Testing



The backend automated test suite completed successfully:



\- Total tests: 55

\- Failures: 0

\- Errors: 0

\- Skipped: 0



\## 11. Future Enhancements



\- Cloud deployment.

\- Real-time notifications.

\- NGO and volunteer verification.

\- Advanced geographical matching.

\- Donation impact analytics.

\- Delivery tracking.

\- Integration with verified relief organizations.



\## 12. Our Vision



ReLink aims to bridge the gap between available resources and real-world needs through intelligent matching, transparent allocation, and technology-driven collaboration.



\*\*Donate with purpose. Distribute with intelligence. ReLink lives.\*\*



