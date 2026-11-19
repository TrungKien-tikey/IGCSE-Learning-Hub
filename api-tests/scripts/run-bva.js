const fs = require("fs");
const path = require("path");
const newman = require("newman");

const ROOT = path.resolve(__dirname, "..");
const POSTMAN_DIR = path.join(ROOT, "postman");
const COLLECTION = path.join(POSTMAN_DIR, "BVA.postman_collection.json");
const ENVIRONMENT =
  process.env.POSTMAN_ENV_FILE ||
  path.join(POSTMAN_DIR, "Dev_Environment.postman_environment.json");
const DATA_FILE = path.join(POSTMAN_DIR, "data", "BVA_Data.json");
const TMP_DIR = path.join(POSTMAN_DIR, "data", ".tmp");
const REPORT_DIR = path.join(ROOT, "reports");

const GROUPS = [
  "createCourse",
  "updateCourse",
  "detailCourse",
  "deleteCourse",
  "createLesson",
  "detailLesson",
  "updateLesson",
  "deleteLesson",
  "approveCourse",
  "completedLesson",
  "studentProgress",
];

const TITLE_PREFIX = "[BVA]";
const ENROLLED_COURSE_TITLE = `${TITLE_PREFIX} Course ENROLLED`;

function readEnvironment() {
  const env = JSON.parse(fs.readFileSync(ENVIRONMENT, "utf8"));
  const map = {};
  for (const entry of env.values || []) {
    map[entry.key] = entry.value;
  }
  return map;
}

const envMap = readEnvironment();
const BASE_URL = (
  process.env.URL_BASE ||
  envMap.url_base ||
  "http://localhost:8000/api"
).replace(/\/+$/, "");
const PASSWORD = process.env.TEST_PASSWORD || envMap.test_password || "";
const TEACHER_EMAIL = process.env.TEACHER_EMAIL || "kien@gmail.com";
const ADMIN_EMAIL = process.env.ADMIN_EMAIL || "T@gmail.com";
const STUDENT_EMAIL = process.env.STUDENT_EMAIL || "M@gmail.com";
const RUN_ID =
  process.env.BVA_RUN_ID ||
  new Date().toISOString().replace(/[-:TZ.]/g, "").slice(0, 14);

async function api(method, urlPath, { token, body } = {}) {
  const headers = {};
  if (token) headers["Authorization"] = `Bearer ${token}`;
  if (body !== undefined) headers["Content-Type"] = "application/json";

  const response = await fetch(`${BASE_URL}${urlPath}`, {
    method,
    headers,
    body: body !== undefined ? JSON.stringify(body) : undefined,
  });
  const text = await response.text();
  let data = null;
  if (text) {
    try {
      data = JSON.parse(text);
    } catch (err) {
      data = text;
    }
  }
  return { status: response.status, data, text };
}

function fail(message) {
  throw new Error(message);
}

async function login(email) {
  const result = await api("POST", "/auth/login", {
    body: { email, password: PASSWORD },
  });
  if (result.status !== 200 || !result.data || !result.data.token) {
    fail(`Dang nhap that bai cho ${email}: HTTP ${result.status} - ${result.text}`);
  }
  return result.data.token;
}

function decodeJwt(token) {
  return JSON.parse(Buffer.from(token.split(".")[1], "base64url").toString("utf8"));
}

async function listTeacherCourses(token) {
  const result = await api("GET", "/courses/teacher", { token });
  if (result.status !== 200 || !Array.isArray(result.data)) {
    fail(`Khong lay duoc danh sach khoa hoc cua giao vien: HTTP ${result.status} - ${result.text}`);
  }
  return result.data;
}

async function createCourse(token, title, price = 1000) {
  const result = await api("POST", "/courses", { token, body: { title, price } });
  if (result.status !== 200) {
    fail(
      `Tao khoa hoc "${title}" that bai: HTTP ${result.status} - ${result.text}. ` +
        "Kiem tra giao vien da duoc duyet va con suat hoc (payment-service)."
    );
  }
  const id = result.data && (result.data.courseId || result.data.id);
  if (!id) fail(`Tao khoa hoc "${title}" khong tra ve id: ${result.text}`);
  return id;
}

async function approveCourse(token, courseId) {
  const result = await api("PUT", `/courses/${courseId}/approve`, { token });
  if (result.status !== 200) {
    fail(`Duyet khoa hoc ${courseId} that bai: HTTP ${result.status} - ${result.text}`);
  }
}

async function createLesson(token, courseId, title, orderIndex = 1) {
  const result = await api("POST", `/courses/${courseId}/lessons`, {
    token,
    body: { title, orderIndex },
  });
  if (result.status !== 200) {
    fail(`Tao bai hoc "${title}" that bai: HTTP ${result.status} - ${result.text}`);
  }
  const id = result.data && (result.data.lessonId || result.data.id);
  if (!id) fail(`Tao bai hoc "${title}" khong tra ve id: ${result.text}`);
  return id;
}

async function cleanup(teacherToken) {
  let courses;
  try {
    courses = await listTeacherCourses(teacherToken);
  } catch (err) {
    console.warn(`[cleanup] Bo qua vi khong lay duoc danh sach khoa hoc: ${err.message}`);
    return;
  }

  for (const course of courses) {
    const title = course.title || "";
    const courseId = course.courseId || course.id;
    if (!courseId || !title.startsWith(TITLE_PREFIX)) continue;

    if (title !== ENROLLED_COURSE_TITLE) {
      const result = await api("DELETE", `/courses/${courseId}`, { token: teacherToken });
      if (![200, 204, 404].includes(result.status)) {
        console.warn(`[cleanup] Khong xoa duoc khoa hoc ${courseId}: HTTP ${result.status}`);
      }
      continue;
    }

    const lessons = await api("GET", `/courses/${courseId}/lessons`, { token: teacherToken });
    const lessonList = Array.isArray(lessons.data) ? lessons.data : [];
    for (const lesson of lessonList) {
      const lessonId = lesson.lessonId || lesson.id;
      if (!lessonId) continue;
      const result = await api("DELETE", `/courses/lessons/${lessonId}`, {
        token: teacherToken,
      });
      if (![200, 404].includes(result.status)) {
        console.warn(`[cleanup] Khong xoa duoc bai hoc ${lessonId}: HTTP ${result.status}`);
      }
    }
  }
}

async function buildFixtures(teacherToken, adminToken, studentToken, studentId) {
  const ownedCourseId = await createCourse(
    teacherToken,
    `${TITLE_PREFIX} ${RUN_ID} Course OWNED`
  );
  const pendingCourseId = await createCourse(
    teacherToken,
    `${TITLE_PREFIX} ${RUN_ID} Course PENDING`
  );

  const disposableCourseIds = [];
  for (let i = 1; i <= 3; i += 1) {
    disposableCourseIds.push(
      await createCourse(teacherToken, `${TITLE_PREFIX} ${RUN_ID} DEL ${i}`)
    );
  }

  const disposableLessonIds = [];
  for (let i = 1; i <= 3; i += 1) {
    disposableLessonIds.push(
      await createLesson(
        teacherToken,
        ownedCourseId,
        `${TITLE_PREFIX} ${RUN_ID} Lesson DEL ${i}`,
        i
      )
    );
  }

  const courses = await listTeacherCourses(teacherToken);
  const enrolledCourse = courses.find((course) => course.title === ENROLLED_COURSE_TITLE);
  const enrolledCourseId = enrolledCourse
    ? enrolledCourse.courseId || enrolledCourse.id
    : await createCourse(teacherToken, ENROLLED_COURSE_TITLE);

  await approveCourse(adminToken, enrolledCourseId);

  const enrollResult = await api("POST", `/courses/${enrolledCourseId}/enroll`, {
    token: studentToken,
  });
  if (![200, 400].includes(enrollResult.status)) {
    fail(
      `Dang ky khoa hoc ${enrolledCourseId} cho hoc sinh that bai: ` +
        `HTTP ${enrollResult.status} - ${enrollResult.text}`
    );
  }

  const enrolledLessonId = await createLesson(
    teacherToken,
    enrolledCourseId,
    `${TITLE_PREFIX} ${RUN_ID} Lesson ENROLLED`,
    1
  );

  return {
    symbols: {
      OWNED: ownedCourseId,
      ENROLLED: enrolledCourseId,
      PENDING: pendingCourseId,
      DISPOSABLE_1: disposableCourseIds[0],
      DISPOSABLE_2: disposableCourseIds[1],
      DISPOSABLE_3: disposableCourseIds[2],
      ENROLLED_LESSON: enrolledLessonId,
      DISPOSABLE_LESSON_1: disposableLessonIds[0],
      DISPOSABLE_LESSON_2: disposableLessonIds[1],
      DISPOSABLE_LESSON_3: disposableLessonIds[2],
      VALID_STUDENT: studentId,
    },
    enrolledCourseId,
    enrolledLessonId,
  };
}

function resolveRow(row, symbols) {
  const resolved = {};
  for (const [key, value] of Object.entries(row)) {
    if (typeof value === "string" && Object.prototype.hasOwnProperty.call(symbols, value)) {
      resolved[key] = symbols[value];
    } else {
      resolved[key] = value;
    }
  }
  return resolved;
}

function runNewman(folder, iterationData, envVars) {
  return new Promise((resolve, reject) => {
    newman.run(
      {
        collection: COLLECTION,
        environment: ENVIRONMENT,
        iterationData,
        folder,
        envVar: envVars,
        reporters: ["cli"],
        timeoutRequest: 30000,
      },
      (err, summary) => {
        if (err) {
          reject(err);
          return;
        }
        resolve(summary);
      }
    );
  });
}

function escapeHtml(value) {
  return String(value === undefined || value === null ? "" : value)
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;");
}

function writeReport(results) {
  fs.mkdirSync(REPORT_DIR, { recursive: true });

  const rows = [];
  let totalAssertions = 0;
  let failedAssertions = 0;

  for (const result of results) {
    for (const execution of result.summary.run.executions) {
      const requestName = execution.item.name;
      const responseCode = execution.response ? execution.response.code : "";
      const assertions = execution.assertions || [];
      if (assertions.length === 0) {
        rows.push({
          group: result.group,
          requestName,
          responseCode,
          assertion: "(khong co assertion)",
          status: "SKIP",
          error: "",
        });
        continue;
      }
      for (const assertion of assertions) {
        totalAssertions += 1;
        const failed = Boolean(assertion.error);
        if (failed) failedAssertions += 1;
        rows.push({
          group: result.group,
          requestName,
          responseCode,
          assertion: assertion.assertion,
          status: failed ? "FAIL" : "PASS",
          error: failed ? assertion.error.message : "",
        });
      }
    }
  }

  const body = rows
    .map(
      (row) =>
        `<tr class="${row.status.toLowerCase()}"><td>${escapeHtml(row.group)}</td><td>${escapeHtml(
          row.requestName
        )}</td><td>${escapeHtml(row.responseCode)}</td><td>${escapeHtml(
          row.assertion
        )}</td><td>${escapeHtml(row.status)}</td><td>${escapeHtml(row.error)}</td></tr>`
    )
    .join("\n");

  const html = `<!doctype html>
<html lang="vi">
<head>
<meta charset="utf-8">
<title>BVA Report</title>
<style>
body { font-family: Segoe UI, Arial, sans-serif; margin: 24px; color: #1f2328; }
h1 { font-size: 20px; }
.summary { margin: 12px 0 20px; }
table { border-collapse: collapse; width: 100%; font-size: 13px; }
th, td { border: 1px solid #d0d7de; padding: 6px 8px; text-align: left; vertical-align: top; }
th { background: #f6f8fa; }
tr.fail td { background: #ffebe9; }
tr.pass td { background: #ffffff; }
tr.skip td { color: #6e7781; }
</style>
</head>
<body>
<h1>BVA - IGCSE Course Service</h1>
<div class="summary">
<p>Run ID: <strong>${escapeHtml(RUN_ID)}</strong></p>
<p>Assertions: <strong>${totalAssertions}</strong> - Failed: <strong>${failedAssertions}</strong></p>
</div>
<table>
<thead><tr><th>Group</th><th>Request</th><th>HTTP</th><th>Assertion</th><th>Status</th><th>Error</th></tr></thead>
<tbody>
${body}
</tbody>
</table>
</body>
</html>`;

  fs.writeFileSync(path.join(REPORT_DIR, "bva-report.html"), html, "utf8");
  return { totalAssertions, failedAssertions };
}

async function main() {
  if (!PASSWORD) {
    fail(
      "Thieu mat khau test. Dien `test_password` trong postman/Dev_Environment.postman_environment.json " +
        "hoac dat bien moi truong TEST_PASSWORD."
    );
  }

  console.log(`Base URL: ${BASE_URL}`);
  console.log(`Run ID  : ${RUN_ID}`);

  const teacherToken = await login(TEACHER_EMAIL);
  const adminToken = await login(ADMIN_EMAIL);
  const studentToken = await login(STUDENT_EMAIL);
  const studentId = decodeJwt(studentToken).userId;
  if (!studentId) fail("Khong doc duoc userId tu JWT cua hoc sinh.");

  let fixtures = { enrolledCourseId: null, enrolledLessonId: null };
  let results = [];
  let runError = null;

  try {
    await cleanup(teacherToken);

    fixtures = await buildFixtures(teacherToken, adminToken, studentToken, studentId);
    console.log(
      `Fixtures: OWNED=${fixtures.symbols.OWNED}, ENROLLED=${fixtures.symbols.ENROLLED}, ` +
        `PENDING=${fixtures.symbols.PENDING}, ENROLLED_LESSON=${fixtures.symbols.ENROLLED_LESSON}`
    );

    const allRows = JSON.parse(fs.readFileSync(DATA_FILE, "utf8"));
    fs.mkdirSync(TMP_DIR, { recursive: true });

    for (const group of GROUPS) {
      const rows = allRows.filter((row) => row.group === group);
      if (rows.length === 0) {
        console.warn(`[${group}] Khong co du lieu, bo qua.`);
        continue;
      }

      const iterationData = rows.map((row) => resolveRow(row, fixtures.symbols));
      const tmpFile = path.join(TMP_DIR, `${group}.json`);
      fs.writeFileSync(tmpFile, JSON.stringify(iterationData, null, 2), "utf8");

      console.log(`\n=== ${group} (${rows.length} iterations) ===`);
      const summary = await runNewman(group, tmpFile, [
        { key: "url_base", value: BASE_URL },
        { key: "test_password", value: PASSWORD },
        { key: "approved_token", value: teacherToken },
        { key: "admin_token", value: adminToken },
        { key: "student_b_token", value: studentToken },
        { key: "student_token", value: studentToken },
      ]);
      results.push({ group, summary });
    }
  } catch (err) {
    runError = err;
  } finally {
    try {
      await cleanup(teacherToken);
    } catch (err) {
      console.warn(`[cleanup] Loi: ${err.message}`);
    }
  }

  const { totalAssertions, failedAssertions } = writeReport(results);
  console.log(`\nBao cao: ${path.join(REPORT_DIR, "bva-report.html")}`);
  console.log(`Tong assertions: ${totalAssertions}, that bai: ${failedAssertions}`);

  if (runError) {
    console.error(`\nRunner loi: ${runError.message}`);
    process.exitCode = 1;
    return;
  }
  if (failedAssertions > 0) {
    process.exitCode = 1;
  }
}

main().catch((err) => {
  console.error(err.message);
  process.exitCode = 1;
});
