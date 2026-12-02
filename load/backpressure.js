import http from 'k6/http';

// #04 백프레셔 재현: 초당 RATE건(기본 2)으로 로그인 사후처리를 일정하게 던진다.
// 앱은 loadtest 프로파일로 기동해야 /dev/backpressure/login-sim 이 열림.
// 지표: MANAGEMENT_ENDPOINTS_WEB_EXPOSURE_INCLUDE=health,info,prometheus 로 /actuator/prometheus를 켠다.
// 실행:
//   docker run --rm -i --add-host=host.docker.internal:host-gateway grafana/k6 run - < load/backpressure.js
// 옵션: -e RATE=2 -e DURATION=120s

const BASE = __ENV.BASE || 'http://host.docker.internal:8080';

export const options = {
  scenarios: {
    login_arrival: {
      executor: 'constant-arrival-rate',   // 응답시간과 무관하게 '도착률'을 고정 (Little's law λ)
      rate: Number(__ENV.RATE || 2),        // 초당 2건
      timeUnit: '1s',
      duration: __ENV.DURATION || '120s',
      preAllocatedVUs: 20,
      maxVUs: 200,
    },
  },
};

export default function () {
  http.post(`${BASE}/dev/backpressure/login-sim`);
}
