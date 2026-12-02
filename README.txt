第 11 组课程预约 Web 项目

项目使用 Java 17、openGauss JDBC 5.0.0、openGauss Lite 5.0.0。
CourseBooking.java 提供页面、预约接口和健康检查。schema.sql 初始化课程表与预约表。
Dockerfile 构建 Web 应用镜像。以下命令使用 Linux Docker 宿主网络，openGauss 运行在宿主机上。

1. 在 openGauss 创建 booking 数据库，设为 UTF-8。创建可登录角色 course_app，
   为该角色设置独立强密码，并配置 pg_hba.conf 允许其通过回环地址访问 booking。
   在 booking 中以数据库管理角色执行：
   gsql -d booking -f schema.sql

2. 启动 openGauss。此例端口为 55440，可将 DB_URL 改为实际端口。通过环境变量传入数据库密码。
   本包所用 openGauss JDBC 5.0.0 发布包采用 jdbc:postgresql URL 前缀。
   export DB_URL='jdbc:postgresql://127.0.0.1:55440/booking?connectTimeout=4'
   read -r -s DB_PASSWORD
   export DB_PASSWORD

3. 构建并运行位于当前目录的 Web 应用。
   若从源码仓库取得代码，先下载并校验 JDBC 驱动：
   curl -fL -o opengauss-jdbc-5.0.0.jar https://repo.maven.apache.org/maven2/org/opengauss/opengauss-jdbc/5.0.0/opengauss-jdbc-5.0.0.jar
   echo '85160cf61b4ee8a62da6f341215241d521bac7c88745dd23851a4d539ecf170d  opengauss-jdbc-5.0.0.jar' | sha256sum -c -
   docker build --network=host -t course-booking:lab34 .
   docker run -d --name course-booking-lab34 --network host \
     -e DB_URL -e DB_PASSWORD -e APP_HOST=127.0.0.1 -e APP_PORT=18080 \
     -e JAVA_TOOL_OPTIONS=-Djava.net.preferIPv4Stack=true course-booking:lab34
   docker ps --filter name=course-booking-lab34
   curl http://127.0.0.1:18080/health
   浏览器访问 http://127.0.0.1:18080/

4. 在新的数据库执行下列命令两次。第一次应为 HTTP 201，第二次应为 HTTP 409。
   curl -i -d 'course=1&student=TST001' http://127.0.0.1:18080/reserve
   可在 gsql 用以下语句核验写入只发生了一次：
   SELECT course_id, student_no FROM booking.reservation ORDER BY course_id, student_no;

5. 实验结束后停止应用。
   docker stop course-booking-lab34

JDBC 依赖来自 Maven Central 的 org.opengauss:opengauss-jdbc:5.0.0。
源码 ZIP 的 JAR 已随包提供，SHA-256 为 85160CF61B4EE8A62DA6F341215241D521BAC7C88745DD23851A4D539ECF170D。
