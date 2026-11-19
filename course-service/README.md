# course-service

Service quản lý khóa học và bài học của IGCSE Learning Hub. Chạy ở cổng `8079`, dùng database `course_db` và RabbitMQ.

## Chạy service

Từ thư mục `course-service`:

```powershell
.\mvnw.cmd spring-boot:run
```

Service import biến môi trường từ `./.env` hoặc `../.env`. Cần đặt `JWT_SECRET` trước khi chạy; các giá trị khác có mặc định trong `src/main/resources/application.properties`.

Kong route liên quan: `/api/courses`, `/api/course`. Cấu hình lại route bằng `docker/kong-full-setup.ps1` từ thư mục gốc nếu chưa có.

## Chạy test

```powershell
.\mvnw.cmd test
```

Bộ test có 49 case và dùng H2 in-memory (`src/test/resources/application.properties`), nên không cần MySQL.

| Nhóm test | File |
|---|---|
| Controller (MockMvc) | `src/test/java/com/igcse/course/controller/CourseControllerTest.java` |
| Service (Mockito) | `src/test/java/com/igcse/course/service/CourseServiceTest.java` |
| Repository (H2) | `src/test/java/com/igcse/course/repository/CourseRepositoryTest.java` |
| Entity/validation | `src/test/java/com/igcse/course/entity/CourseEntityTest.java` |
| JWT utility | `src/test/java/com/igcse/course/util/JwtUtilsTest.java` |
| Payment client | `src/test/java/com/igcse/course/client/PaymentClientTest.java` |
| RabbitMQ listener | `src/test/java/com/igcse/course/listener/PaymentListenerTest.java` |

Dependency test: `spring-boot-starter-test`, `h2`, `spring-security-test`.

Báo cáo API/BVA và bug report riêng của service nằm tại `../qa-docs/course-service/`.
