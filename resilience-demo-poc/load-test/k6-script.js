//    import http from 'k6/http';
//    import { sleep, check } from 'k6';
//
//    export const options = {
//      vus: 10, // 10 virtual users
//      duration: '60s', // for 60 seconds
//    };
//
//    export default function () {
//      const res = http.get('http://localhost:30080/');
//      check(res, { 'status was 200': (r) => r.status == 200 });
//      sleep(1);
//    }
import http from 'k6/http';
import { sleep, check } from 'k6';

export const options = {
  vus: 10,
  duration: '30s',
};

export default function () {
  const res = http.get('http://localhost:8080/');
  check(res, { 'status was 200': (r) => r.status == 200 });
  sleep(0.1);  // ← reduce from 1s to 0.1s
}