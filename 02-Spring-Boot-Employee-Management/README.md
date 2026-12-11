# Employee Management API

Spring Boot 3.5.7, Java 21, MongoDB. Maven does not need to be installed.

## First: add the Maven wrapper
This zip does **not** include `mvnw`, `mvnw.cmd` or `.mvn/`. To get them:

1. Open https://start.spring.io, choose **Maven**, **Java**, Java **21**, and click **Generate**.
2. Extract the download and copy `mvnw`, `mvnw.cmd` and the `.mvn` folder into this folder, next to `pom.xml`.

## You need
1. **JDK 21**. Check with `java -version`. On Windows, `JAVA_HOME` must point to the JDK folder.
2. **MongoDB** on `localhost:27017`. Use MongoDB Community Server, `docker compose up -d`, or Atlas (see below).
3. **Internet** on the first run, so the wrapper can download Maven and the libraries.

## Run

Windows (PowerShell):

    .\mvnw.cmd clean install
    .\mvnw.cmd spring-boot:run

macOS / Linux:

    chmod +x mvnw
    ./mvnw clean install
    ./mvnw spring-boot:run

Swagger UI: http://localhost:8080/swagger-ui/index.html

## MongoDB Atlas
Set the connection string before running.

    PowerShell:   $env:MONGODB_URI="mongodb+srv://USER:PASSWORD@CLUSTER/employee_db"
    macOS/Linux:  export MONGODB_URI="mongodb+srv://USER:PASSWORD@CLUSTER/employee_db"

## Endpoints
| Method | URL |
|---|---|
| POST | /api/employees |
| GET | /api/employees |
| GET | /api/employees/{id} |
| PUT | /api/employees/{id} |
| DELETE | /api/employees/{id} |
| GET | /api/employees/department/{department} |
| GET | /api/employees/type/{type} |

## Sample request
`joiningDate` must be today or later.

```json
{
  "firstName": "Arun",
  "lastName": "Kumar",
  "email": "arun@gmail.com",
  "mobileNumber": "9876543210",
  "dateOfBirth": "1998-05-15",
  "gender": "MALE",
  "department": "IT",
  "designation": "Software Developer",
  "salary": 45000.00,
  "joiningDate": "2026-12-31",
  "employmentType": "FULL_TIME",
  "experience": 3,
  "skills": ["Java", "Spring Boot", "MongoDB"],
  "pinCode": "600119",
  "address": "Sholinganallur, Chennai, Tamil Nadu"
}
```

To see the data, open MongoDB Compass: database `employee_db`, collection `employees`.
