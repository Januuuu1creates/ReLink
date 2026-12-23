# ReLink
### Smart Donation & Resource Distribution Platform

**Amazon Night Out Hackathon Project**

ReLink is a centralized platform that connects donors and NGOs, helping match available donations with real-world resource requirements through intelligent matching and transparent allocation.

---

## The Problem

Resource donations are often fragmented across multiple channels. NGOs struggle to identify available resources, while donors lack visibility into where their contributions are needed most.

This leads to:
- Mismatches between donations and requirements.
- Inefficient resource distribution.
- Poor visibility into available resources.
- Difficulties tracking allocations.

## Our Solution

ReLink bridges this gap through a centralized digital platform that:

- Connects donors with NGOs.
- Allows NGOs to publish resource requirements.
- Automatically identifies potential donation-request matches.
- Recommends matches using category and location.
- Tracks resource allocation and quantity availability.

## Key Features

| Feature | Description |
|---|---|
| Authentication | Secure registration and JWT login |
| Role Management | DONOR, NGO, VOLUNTEER and ADMIN roles |
| Donation Management | Create and track resource donations |
| Resource Requests | Create and manage resource requirements |
| Smart Matching | Category and location-based matching |
| Allocation Management | Reserve, update and cancel allocations |
| Quantity Tracking | Maintains available and requested quantities |

## Resource Categories

- Winter Clothing
- Blankets
- Food & Essentials
- Books & Education

## Technology Stack

**Backend**
- Java 21
- Spring Boot
- Spring Security
- Spring Data JPA and Hibernate
- JWT
- Maven

**Frontend**
- React
- Vite
- JavaScript
- Axios
- React Router
- CSS
- Lucide Icons

**Database & Testing**
- MySQL
- H2 Database

## System Architecture

```text
        USER
         |
         v
  REACT FRONTEND
         |
      REST APIs
         |
         v
  SPRING BOOT BACKEND
         |
   -----------------
   |       |       |
 Auth   Matching  Allocation
         |
         v
       MySQL