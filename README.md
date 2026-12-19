# HDF Routing Service — DRS research POC

Backend riêng cho bài toán lập lịch **một field collector / một ngày**. Java 21 + Spring Boot 4.1 + Google OR-Tools Java; routing/matrix dùng Valhalla self-host từ road graph OSM. Không cần API Google Routes/Distance Matrix, không cần Python. Repo public chỉ chứa dữ liệu giả lập; **không nhập hồ sơ, PII, vị trí khách hàng thật hay thông tin xác thực**.

## Trạng thái

POC code, chưa chứng nhận production. API + adapter + solver là các module logic trong **một Java deployable**, và Valhalla chạy container riêng. Synthetic là mặc định, không tự fallback từ Valhalla. Chưa kết nối hệ thống nghiệp vụ, geocoder, HDS Admin, DB, Redis hoặc auth. Chưa có live traffic. Giờ nghỉ bắt buộc ở một điểm đã chọn, một time window mỗi task. Chỉ một FC và tối đa 60 tasks/request. Giờ trong request là giây tính từ 00:00 giờ địa phương Việt Nam; thời lượng là giây, quãng đường mét. Mốc ngày chỉ để định danh kế hoạch, chưa hỗ trợ matrix theo giờ xuất phát.

## Chạy nhanh (Docker)

Yêu cầu Docker Engine + Compose. Từ thư mục repo:

```sh
docker compose up --build -d api
curl -fsS http://127.0.0.1:8080/actuator/health
curl -fsS -H 'Content-Type: application/json' --data-binary @fixtures/urban-30.json http://127.0.0.1:8080/api/v1/schedule/optimize
```

Hoặc JDK 21 + Maven:

```sh
mvn -B verify
mvn spring-boot:run
```

## Chạy Valhalla thật

1. Tải OSM PBF của vùng nghiên cứu Việt Nam từ nguồn được cấp phép (ví dụ [Geofabrik](https://download.geofabrik.de/asia/vietnam.html)). Lưu duy nhất extract cần thiết vào `data/valhalla/`. Không commit PBF/tiles. Ghi ngày và SHA256 của extract; dùng nhãn snapshot phù hợp.
2. Sao chép `.env.example` thành `.env`, đặt `ROUTING_PROVIDER=valhalla`, `GRAPH_VERSION=<extract-date-and-hash>`; image tag được cấu hình trong `.env`, kiểm tra hỗ trợ kiến trúc trước khi tải.
3. `docker compose --profile real up -d valhalla`; theo dõi `docker compose logs -f valhalla` cho tới khi build tile xong. Không expose Valhalla ra Internet.
4. `docker compose up --build -d api`; gọi `/api/v1/routing/matrix` để smoke test 2 điểm đã xác minh trên road graph, rồi mới chạy planner. Nếu engine trả lỗi, không có fallback synthetic. Mỗi batch matrix tối đa 20×20 và route tối đa 16 locations; giới hạn thực tế còn phụ thuộc config của engine. Graph version là nhãn do operator cung cấp, không phải hash tự xác minh.

Tham khảo [Valhalla Docker](https://github.com/valhalla/valhalla/blob/master/docker/README.md), [Matrix API](https://valhalla.github.io/valhalla/api/matrix/), [Route API](https://valhalla.github.io/valhalla/api/route/api-reference/), [OR-Tools Java](https://developers.google.com/optimization/install/java). OSM attribution © OpenStreetMap contributors, xem [ODbL](https://www.openstreetmap.org/copyright). Google Maps chỉ là renderer dự kiến, chưa tích hợp; cần duyệt điều khoản và bảo mật trước UAT.

## API / benchmark

| Endpoint | Mục đích |
|---|---|
| `GET /actuator/health` | Health của Java process (không xác minh Valhalla đã sẵn sàng) |
| `POST /api/v1/routing/matrix` | `{"points":[{"lat":10.8,"lon":106.6},{"lat":10.81,"lon":106.62}],"mode":"MOTORCYCLE"}` |
| `POST /api/v1/routing/route` | Cùng contract với matrix, thứ tự không đổi; geometry polyline6 ở real provider |
| `POST /api/v1/schedule/optimize?includeRoute=true` | OR-Tools; request mẫu ở `fixtures/` |
| `POST /api/v1/schedule/baseline?includeRoute=false` | Greedy cheapest insertion với cùng constraint/chi phí |

```sh
# Node >= 22; Java API đang chạy
node scripts/generate-fixtures.mjs
node scripts/benchmark.mjs urban-30 rural-20
# kết quả tại benchmark-results/results.json (gitignored)
```

Đọc [Research & roadmap](docs/research-plan.md), [API contract](docs/api.md), [OpenAPI](docs/openapi.yaml). Không so sánh raw objective giữa profile khác nhau; chỉ so các baseline trên cùng profile/matrix. Các số liệu synthetic không đại diện năng lực FC hay độ chính xác của Valhalla. Không dùng lịch POC để điều động nhân viên thực.
