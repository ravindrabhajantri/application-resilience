# Demo Steps

## Prerequisites

*   Java 17 or higher
*   Maven
*   Docker (for building service images and for Istio, Kiali, Grafana)
*   kubectl
*   Helm
*   k6

## 1. Build Docker Images for Services

Navigate to each service directory (`services/service-a`, `services/service-b`, `services/service-c`) and build a Docker image. Replace `your-docker-repo` with your actual Docker repository.

```bash
# Example for service-a
cd services\service-a
mvn clean install
docker build -t service-a:1.0 .

# Repeat for service-b and service-c
cd services\service-b
mvn clean install
docker build -t service-b:1.0 .

cd services\service-c
mvn clean install
docker build -t service-c:1.0 .

or 
mvn -f services/service-a/pom.xml clean install
docker build -t service-a:1.0 -f services/service-a/Dockerfile .
mvn -f services/service-b/pom.xml clean install
docker build -t service-b:1.0 -f services/service-a/Dockerfile .
mvn -f services/service-c/pom.xml clean install
docker build -t service-c:1.0 -f services/service-a/Dockerfile .
helm install resilience ./helm/resilience-poc
```

## 2. Deploy Services using Helm

Navigate to the project root and deploy the umbrella Helm chart. Remember to replace `your-docker-repo` with your actual Docker repository in the `values.yaml` files of the child charts, or override them during installation.

```bash
cd helm/resilience-poc
helm dependency update
helm install resilience .
```
*(Note: You might need to update the `image.repository` in `helm/resilience-poc/charts/*/values.yaml` files to point to your Docker images before running `helm install`.)*

## 3. Install Istio and Add-Ons
```bash
# Install Istio using below command
istioctl install --set profile=demo -y

# Apply the add-ons for monitoring and observability  
kubectl apply -f istio/addOns/prometheus.yaml
kubectl apply -f istio/addOns/grafana.yaml
kubectl apply -f istio/addOns/jaeger.yaml
kubectl apply -f istio/addOns/kiali.yaml
kubectl apply -f istio/addOns/tracing.yaml
kubectl apply -f istio/addOns/obsevability-gateway.yaml

#Add tracing configuration to the istio-system namespace. This will allow us to see the traces in Jaeger.
kubectl edit configmap istio -n istio-system
#Modify defaultConfig to:
defaultConfig:
  discoveryAddress: istiod.istio-system.svc:15012
  tracing:
    sampling: 100
    
# Verify the add-ons are running
kubectl get pods -n istio-system
kubectl get gateway -n istio-system

#Open the Addons. Run each of the following commands in separate terminal windows to keep them running.
istioctl dashboard grafana
istioctl dashboard prometheus
istioctl dashboard kiali
istioctl dashboard jaeger

```

## 4. Apply the Istio Configurations

Apply the destination rules, virtual services, and fault injection configurations using `kubectl`:

```bash
# get the service name
kubectl get svc

#Modify the hosts field in the destination rules and virtual services to match the service names in your cluster if they are different from the ones used in the example.
to the service names in your cluster if they are different from the ones used in the example.

# Destination Rules
kubectl apply -f istio/destinationrules/service-b.yaml
kubectl apply -f istio/destinationrules/service-c.yaml

# Virtual Services
kubectl apply -f istio/virtualservices/service-b.yaml
kubectl apply -f istio/virtualservices/service-c.yaml

# Fault Injection (optional)
# kubectl apply -f istio/fault-injection/delay.yaml
# kubectl apply apply -f istio/fault-injection/http-error.yaml
```
## 5. Istio Side Car Injection

Istio side car injection: This can be automated but for demo purposes, we will do it manually. Run the below command to inject the side car into the service-a deployment. This will allow us to see the traffic flow and metrics in Kiali and Grafana.

```bash
#run the command to enable injection 
kubectl label namespace default istio-injection=enabled

# Restart the the pods to apply the changes. This will cause a brief downtime, so it's best to do this before starting the load test.
kubectl rollout restart deployment
```

## 6. Demo Scenarios
| Step | Istio | Resilience4j | Service B | Service C | Expected Behaviour | Kiali | Jaeger | K6 | Remarks |
|-----|------|--------------|-----------|-----------|--------------------|-------|--------|----|----|
| Baseline | Disable (only Route) | Disabled | Simple pass-through | Always success | Normal request flow A→B→C | Clean graph, low latency | Single span chain B→C | 100% success, low latency  avg=61.27ms min=17.4ms med=30.07ms max=556.44ms p(90)=60.18ms p(95)=346.41ms failures: 0.00% 0 out of 190|
| Fault Injection | Delay 5s at Service-C | Disabled | Calls C normally | Always success | requests slow | Latency spikes | C spans ~5s | High response times avg=2.35s min=17.03ms med=168.75ms max=5.06s p(90)=5.03s p(95)=5.04s failures: 0.00%  0 out of 67 Note: max 5.06 shows the dely|
| Timeout | Delay 5s at Service-C + Timeout 2s at Service-B | Disabled | Calls C normally, throws timeout to A. A shows error | Always success | Requests timeout before delay finishes | Error rate appears | C span ends with timeout | Failed requests avg=1.08s   min=11.58ms med=2s      max=2.18s   p(90)=2.02s   p(95)=2.05s failures: 53.00% 53 out of 100 Note: max has reduced to 2.18s. success are fast 11.58|
| Retry (exclude for timeouts)| Delay 5s at Service C + Timeout 2s + Retry (3) at Service B | Disabled | Calls C normally, throws timeout to A. A shows error | Always success | Retries triggered on timeout | Increased traffic due to retries | Multiple spans for retries | Higher latency avg=1.01s   min=12.86ms med=43.39ms max=2.03s   p(90)=2.01s   p(95)=2.02s Note: there is no diff in above as retry added for non timeout errors|
| Circuit Breaker | Retry + Timeout + Circuit Breaker at B, delay at C | Disabled | Calls C normally | Always success | Circuit opens when failures accumulate | Traffic drops suddenly | Errors increase then stop | High error rate avg=62.8ms   min=4.82ms   med=14.49ms  max=2.03s    p(90)=49.43ms  p(95)=97.86ms failures:99.47% 191 out of 192  Note: | avg=62.8ms fast failures max=2.03s 1-2 req hit timeout med=14.49ms most req failed fast (no wait)
| Application + Istio Resilience | delay at C, N/W timeout & N/W retry at B | CircuitBreaker, Bulkhead enabled | Fallback method active | Always success | Failures handled by fallback | Traffic still visible | B span shows fallback | There was no diff from above as CB was breaking at Istio | avg=86.84ms  min=4.74ms  med=11.01ms  max=2.03s    p(90)=23.51ms  p(95)=103.34ms 98.39% 184 out of 187
| 8 Full Resilience | Retry + Timeout | CircuitBreaker + Bulkhead | Fallback + protection | Always success | Mesh handles network, app handles logic | Stable traffic | Retries + fallback visible | Stable success rate |

## 7. Run the Load Test

Open a new terminal and run the k6 load test:

```bash
#install K6 if you haven't already. execute below command from command prompt or terminal 
winget install k6

#After successful installation, run the scripts. Change the 8080 to nodeport port.
k6 run load-test/k6-script.js
```

## 8. Observe the Results

Open the Kiali and Grafana dashboards to observe the traffic flow, circuit breaker status, and other metrics.

## 9. Uninstall and Clean Up
```bash
# Uninstall Istio
istioctl uninstall --purge
kubectl delete namespace istio-system

# Uninstall the Helm release
helm uninstall resilience -n default
```
Exponential backoff
failure %
timeouts
slowness
Error/failures

At timeout and retry
there were more failures than only timeout.
The retry is actually making it worse here because:
50% of requests hit 5s delay on service-c
→ Each times out at 2s
→ Retried 3 times
→ All 3 retries ALSO hit the 50% delay chance
→ More total failures than without retry
so  added retry conditions so it only retries on specific errors