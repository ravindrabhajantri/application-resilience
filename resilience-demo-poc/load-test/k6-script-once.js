import http from 'k6/http';
import { check } from 'k6';

export const options = {
  vus: 1,
  iterations: 1,
};

export default function () {
  const res = http.get('http://localhost:8080/');
  check(res, { 'status was 200': (r) => r.status == 200 });
  console.log(`Status: ${res.status}, Duration: ${res.timings.duration}ms`);
}