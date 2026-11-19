# IGCSE Learning Hub

Nền tảng học tập trực tuyến dành cho học sinh và giáo viên IGCSE. Hệ thống được xây dựng theo kiến trúc microservices, hỗ trợ quản lý người dùng, khóa học, bài thi, thanh toán, giao tiếp và phân tích kết quả học tập bằng AI.

## 1. Giới thiệu

IGCSE Learning Hub cung cấp môi trường học tập trực tuyến, trong đó:

- Học sinh có thể tham gia khóa học và làm bài thi.
- Giáo viên có thể tạo, cập nhật và quản lý khóa học.
- Quản trị viên có thể xét duyệt khóa học và quản lý hệ thống.
- Hệ thống hỗ trợ chấm điểm, phân tích kết quả và đưa ra gợi ý học tập.
- Các service giao tiếp với nhau thông qua REST API và RabbitMQ.

## 2. Chức năng chính

- Đăng ký, đăng nhập và xác thực người dùng bằng JWT.
- Phân quyền theo vai trò: học sinh, giáo viên, quản trị viên.
- Quản lý thông tin người dùng.
- Tạo, cập nhật, xét duyệt và quản lý khóa học.
- Quản lý bài thi, câu hỏi và câu trả lời.
- Chấm điểm bài thi.
- Phân tích kết quả học tập bằng AI.
- Đưa ra nhận xét và gợi ý cải thiện kết quả học tập.
- Hỗ trợ thanh toán.
- Giao tiếp và gửi thông báo.
- Kiểm thử API tự động bằng Postman/Newman.
- Kiểm thử unit/integration cho course-service bằng JUnit 5, Mockito và H2.
- Lưu báo cáo kiểm thử và báo cáo lỗi tại [`qa-docs/`](qa-docs/).
- Theo dõi trạng thái service qua Actuator và endpoint định dạng Prometheus.

## 3. Công nghệ sử dụng

### Backend

- Java 17
- Spring Boot 3.2.3
- Spring Web
- Spring Data JPA
- Spring Security
- JWT
- Spring AMQP / RabbitMQ
- Spring Boot Actuator + Micrometer Prometheus
- JUnit 5, Mockito, MockMvc, Spring Security Test, H2 (test)

### Frontend

- React
- Vite
- Tailwind CSS
- Axios
- React Router

### Kiểm thử và QA

- Postman + Newman
- Node.js 18 trở lên cho BVA runner
- Dữ liệu BVA dạng JSON trong `api-tests/postman/data/BVA_Data.json`
- Báo cáo HTML từ `api-tests/scripts/run-bva.js`
- Báo cáo QA Excel trong `qa-docs/`

### Hạ tầng và công cụ

- MySQL 8
- RabbitMQ
- Kong API Gateway
- Konga
- Docker Compose
- Prometheus metrics endpoint `/actuator/prometheus` (cấu hình mẫu tại `docker/prometheus/prometheus.yml`; compose hiện chưa khởi chạy container Prometheus/Grafana)

## 4. Kiến trúc hệ thống

Hệ thống sử dụng kiến trúc microservices. Frontend gửi request thông qua Kong API Gateway. Các backend service sử dụng database riêng và trao đổi sự kiện thông qua RabbitMQ khi cần.

![Sơ đồ kiến trúc hệ thống](./docs/images/KTHT.png)

### Các service

| Service | Port | Chức năng |
|---|---:|---|
| Auth Service | `8080` | Đăng ký, đăng nhập và xác thực |
| AI Service | `8082` | Chấm điểm và phân tích kết quả |
| User Service | `8083` | Quản lý người dùng |
| Payment Service | `8084` | Xử lý thanh toán |
| Exam Service | `8085` | Quản lý bài thi |
| Course Service | `8079` | Quản lý khóa học |
| Communication Service | `8089` | Chat và thông báo |

Kong không tự động có route khi chỉ chạy `docker compose up -d`. Sau khi các backend service đã chạy, cấu hình services/routes/CORS bằng:

```powershell
powershell -ExecutionPolicy Bypass -File .\docker\kong-full-setup.ps1
```

Script dùng `host.docker.internal`, nên backend phải chạy trên máy host (không nằm trong compose).

## 5. Hướng dẫn cài đặt và chạy

### Yêu cầu

- Java 17
- Node.js 18 trở lên và npm
- Docker Desktop
- Git
- PowerShell trên Windows (để chạy script cấu hình Kong)

Maven Wrapper có sẵn trong từng service (`mvnw`, `mvnw.cmd`), không cần cài Maven riêng.

### Cấu hình môi trường

Từ thư mục gốc của dự án:

```powershell
Copy-Item .env.example .env
```

Điền các giá trị vào `.env`, đặc biệt là `JWT_SECRET` (bắt buộc, không có giá trị mặc định). Các service import file này qua `spring.config.import=optional:file:./.env[.properties],optional:file:../.env[.properties]`, nên có thể đặt `.env` ở gốc repo hoặc trong thư mục service.

`JWT_SECRET` phải giống nhau giữa `auth-service`, `user-service`, `course-service`, `exam-service`, `ai-service` và `communication-service`. Các khóa khác như `DB_*`, `RABBITMQ_*`, `VNPAY_*`, `OPENAI_API_KEY`, `MAIL_*` có giá trị mặc định hoặc chỉ cần khi dùng tính năng tương ứng.

`.env` nằm trong `.gitignore`; không commit file này lên repository.

### Khởi chạy hạ tầng

Từ thư mục gốc của dự án:

```bash
docker compose up -d
```

Docker Compose khởi chạy MySQL, phpMyAdmin, RabbitMQ, Kong Database, Kong Migration, Kong API Gateway và Konga. Compose **không** khởi chạy backend service, Prometheus hay Grafana.

Các địa chỉ truy cập:

| Thành phần | Địa chỉ |
|---|---|
| MySQL | `localhost:3306` |
| phpMyAdmin | http://localhost:8081 |
| RabbitMQ Management | http://localhost:15672 |
| Kong Proxy | http://localhost:8000 |
| Kong Admin API | http://localhost:8001 |
| Konga | http://localhost:1337 |

Thông tin mặc định:

```text
MySQL username: root
MySQL password: root
RabbitMQ username: guest
RabbitMQ password: guest
```

Database được khởi tạo từ [`docker/init-db.sql`](docker/init-db.sql): `auth_db`, `user_db`, `exam_db`, `course_db`, `ai_db`, `communication_db`. `payment_db` sẽ được service tạo khi chạy vì URL datasource có `createDatabaseIfNotExist=true`.

### Chạy backend

Ví dụ chạy Auth Service từ PowerShell:

```powershell
cd auth-service
.\mvnw.cmd spring-boot:run
```

Các service backend khác được chạy tương tự:

```text
ai-service
auth-service
communication-service
course-service
exam-service
payment-service
user-service
```

### Chạy frontend

```bash
cd frontend
npm install
npm run dev
```

Frontend chạy tại:

```text
http://localhost:5173
```

Kiểm tra lint và build:

```bash
npm run lint
npm run build
```

Lưu ý: `npm run lint` hiện vẫn báo nhiều lỗi/warning cũ trong mã nguồn frontend; lệnh trên dùng để kiểm tra trạng thái, chưa phải gate bắt buộc.

## 6. Kiểm thử

### Unit test course-service

Từ thư mục `course-service`:

```powershell
.\mvnw.cmd test
```

Bộ test hiện có **49 test case**, dùng H2 in-memory nên **không cần MySQL đang chạy**. Cấu hình test nằm tại `course-service/src/test/resources/application.properties`.

Phạm vi đã có:

| Lớp | Công cụ | File test |
|---|---|---|
| Controller | `@WebMvcTest` + MockMvc + `@MockBean` | `CourseControllerTest.java` |
| Service | Mockito | `CourseServiceTest.java` |
| Repository | `@DataJpaTest` + H2 | `CourseRepositoryTest.java` |
| Entity/validation | JUnit 5 | `CourseEntityTest.java` |
| JWT utility | JUnit 5 + `ReflectionTestUtils` | `JwtUtilsTest.java` |
| Payment client | Mockito | `PaymentClientTest.java` |
| RabbitMQ listener | Mockito | `PaymentListenerTest.java` |

Các dependency test được khai báo trong `course-service/pom.xml`: `spring-boot-starter-test`, `h2`, `spring-security-test`.

### API test bằng Postman/Newman

Cần có hạ tầng, backend và Kong route như mục 5 trước khi chạy.

Từ thư mục `api-tests`:

```bash
npm install
npm run test:unit
npm run test:bva
npm run test:api
```

Giải thích:

- `npm run test:unit` chạy Postman collection `postman/UnitTest_IGCSE_Collections.postman_collection.json` bằng Newman với `postman/Dev_Environment.postman_environment.json`. Đây là tên script cũ; không phải JUnit của `course-service`.
- `npm run test:bva` chạy `scripts/run-bva.js`: đăng nhập, tạo/dọn fixture, chạy 61 dòng dữ liệu trong `postman/data/BVA_Data.json` và ghi `reports/bva-report.html`. Kết quả hiện tại là 90 assertion, 0 failed.
- `npm run test:api` chạy cả hai lệnh trên theo thứ tự.

Biến môi trường hỗ trợ của BVA runner:

| Biến | Ý nghĩa | Mặc định |
|---|---|---|
| `URL_BASE` | Base URL API qua Kong | `url_base` trong environment hoặc `http://localhost:8000/api` |
| `TEST_PASSWORD` | Mật khẩu các tài khoản test | `test_password` trong environment |
| `TEACHER_EMAIL` | Giáo viên đã được duyệt | `kien@gmail.com` |
| `ADMIN_EMAIL` | Quản trị viên | `T@gmail.com` |
| `STUDENT_EMAIL` | Học sinh | `M@gmail.com` |
| `BVA_RUN_ID` | Tiền tố fixture/report | timestamp hiện tại |
| `POSTMAN_ENV_FILE` | Đường dẫn environment file khác | `postman/Dev_Environment.postman_environment.json` |

Các account demo phải tồn tại; giáo viên cần có slot khóa học từ `payment-service` để tạo course. Mật khẩu demo trong environment file chỉ dùng cho môi trường local; không dùng cho production và không commit credential thật.

`api-tests/reports/` và `api-tests/postman/data/.tmp/` nằm trong `.gitignore` của `api-tests`.

### Báo cáo QA

- `qa-docs/system-wide/`: bộ report/lỗi toàn hệ thống.
- `qa-docs/course-service/`: report API, report BVA và bug report đã normalize riêng cho course-service.

## 7. Kết quả, hạn chế và hướng phát triển

### Kết quả đạt được

- Xây dựng hệ thống backend theo kiến trúc microservices.
- Hoàn thành các chức năng xác thực, quản lý người dùng, khóa học và bài thi.
- Tích hợp JWT để bảo mật API.
- Tích hợp RabbitMQ cho giao tiếp bất đồng bộ giữa các service.
- Tích hợp Kong API Gateway kèm script cấu hình services/routes/CORS.
- Có 49 unit test cho course-service, chạy hoàn toàn bằng H2.
- Có bộ Postman BVA với 61 ca/90 assertion, báo cáo HTML được tạo tự động.
- Lưu trữ báo cáo kiểm thử và báo cáo lỗi trong `qa-docs/`.

### Hạn chế hiện tại

- Các backend service hiện vẫn cần được khởi chạy riêng.
- Docker Compose chưa đóng gói toàn bộ backend service.
- Một số chức năng AI phụ thuộc vào cấu hình API bên ngoài.
- Chưa có quy trình CI/CD hoàn chỉnh.
- Frontend lint chưa sạch (nhiều lỗi/warning cũ).
- Một số báo cáo cũ trong `api-tests/reports/` có thể chứa token demo; cần sanitize trước khi công khai repository.

### Hướng phát triển trong tương lai

- Đóng gói toàn bộ backend service bằng Docker.
- Xây dựng quy trình CI/CD với Jenkins hoặc GitHub Actions.
- Mở rộng unit/integration test sang các service khác và đưa vào pipeline.
- Cải thiện khả năng mở rộng và cân bằng tải.
- Tăng cường bảo mật và quản lý cấu hình theo từng môi trường.
- Hoàn thiện hệ thống phân tích và gợi ý học tập bằng AI.
