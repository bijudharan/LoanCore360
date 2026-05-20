// Gateway path prefixes per microservice.
//
// The api-gateway runs Spring Cloud Gateway with
// `spring.cloud.gateway.discovery.locator.enabled=true` and
// `lower-case-service-id=true`, so every Eureka-registered service is
// reachable as `/{service-id-lowercase}/<original-controller-path>`.
// The service-id prefix is stripped before the request is forwarded
// downstream - i.e. the controller still sees its original mapping.
//
// Spring application names that map to these prefixes:
//   identity-service                    → /identity-service
//   loancore360-m22  (loan-app-mngmt)   → /loancore360-m22
//   product-service                     → /product-service
//   appraisal-service                   → /appraisal-service
//   loanAccountandDisbursement          → /loanaccountanddisbursement
//   loan-servicing-service              → /loan-servicing-service
//   gl-ledger-service                   → /gl-ledger-service
//   delinquency-collections-npamodule   → /delinquency-collections-npamodule
//   Notification                        → /notification
//   loancore360-analytics               → /loancore360-analytics
export const SVC = {
  IDENTITY: '/identity-service',
  LOAN_APP: '/loancore360-m22',
  PRODUCT: '/product-service',
  APPRAISAL: '/appraisal-service',
  LOAN_ACCOUNT: '/loanaccountanddisbursement',
  SERVICING: '/loan-servicing-service',
  GL: '/gl-ledger-service',
  COLLECTIONS: '/delinquency-collections-npamodule',
  NOTIFICATION: '/notification',
  ANALYTICS: '/loancore360-analytics',
};
