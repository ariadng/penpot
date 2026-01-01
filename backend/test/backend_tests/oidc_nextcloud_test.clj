;; This Source Code Form is subject to the terms of the Mozilla Public
;; License, v. 2.0. If a copy of the MPL was not distributed with this
;; file, You can obtain one at http://mozilla.org/MPL/2.0/.
;;
;; Copyright (c) KALEIDOS INC

(ns backend-tests.oidc-nextcloud-test
  "Unit tests for NextCloud OAuth2 integration (Issue #1109)
   Tests the parse-attr-path function and attribute extraction
   with NextCloud's non-standard nested JSON response format."
  (:require
   [app.auth.oidc :as oidc]
   [clojure.test :as t]))

;; Access private functions for testing
(def parse-attr-path #'oidc/parse-attr-path)
(def qualify-props #'oidc/qualify-props)
(def process-user-info #'oidc/process-user-info)

(t/deftest parse-attr-path-standard
  (t/testing "Standard attribute paths (single level)"
    (let [provider {:type "oidc" :id "oidc"}]
      (t/is (= [:oidc/email]
               (parse-attr-path provider "email")))
      (t/is (= [:oidc/name]
               (parse-attr-path provider "name")))
      (t/is (= [:oidc/sub]
               (parse-attr-path provider "sub"))))))

(t/deftest parse-attr-path-nextcloud
  (t/testing "NextCloud nested attribute paths (multi-level)"
    (let [provider {:type "oidc" :id "oidc"}]
      ;; Test NextCloud's nested structure: ocs.data.email
      (t/is (= [:oidc/ocs :data :email]
               (parse-attr-path provider "ocs__data__email")))

      ;; Test NextCloud's nested structure: ocs.data.display-name
      (t/is (= [:oidc/ocs :data :display-name]
               (parse-attr-path provider "ocs__data__display-name")))

      ;; Test NextCloud's nested structure: ocs.data.id
      (t/is (= [:oidc/ocs :data :id]
               (parse-attr-path provider "ocs__data__id"))))))

(t/deftest qualify-props-test
  (t/testing "Property qualification with provider namespace"
    (let [provider {:type "oidc" :id "oidc"}
          props {:email "test@example.com"
                 :name "Test User"
                 :sub "12345"}
          result (qualify-props provider props)]
      (t/is (= "test@example.com" (:oidc/email result)))
      (t/is (= "Test User" (:oidc/name result)))
      (t/is (= "12345" (:oidc/sub result))))))

(t/deftest qualify-props-nextcloud-nested
  (t/testing "Property qualification with NextCloud nested structure"
    (let [provider {:type "oidc" :id "oidc"}
          ;; Simulate NextCloud's response structure
          props {:ocs {:data {:id "testuser123"
                              :email "user@nextcloud.local"
                              :display-name "Test User"}}}
          result (qualify-props provider props)]
      ;; The nested structure should be preserved with namespace prefix
      (t/is (= {:data {:id "testuser123"
                       :email "user@nextcloud.local"
                       :display-name "Test User"}}
               (:oidc/ocs result))))))

(t/deftest nextcloud-attribute-extraction
  (t/testing "Extracting email from NextCloud nested response"
    (let [provider {:type "oidc"
                    :id "oidc"
                    :email-attr "ocs__data__email"
                    :name-attr "ocs__data__display-name"}
          ;; Simulate the qualified props after qualify-props
          props {:oidc/ocs {:data {:id "testuser123"
                                   :email "user@nextcloud.local"
                                   :display-name "Test User"}}}

          ;; Test email extraction
          email-path (parse-attr-path provider (:email-attr provider))
          email (get-in props email-path)

          ;; Test name extraction
          name-path (parse-attr-path provider (:name-attr provider))
          name (get-in props name-path)]

      (t/is (= [:oidc/ocs :data :email] email-path))
      (t/is (= "user@nextcloud.local" email))

      (t/is (= [:oidc/ocs :data :display-name] name-path))
      (t/is (= "Test User" name)))))

(t/deftest process-user-info-nextcloud
  (t/testing "Full user info processing with NextCloud response"
    (let [provider {:type "oidc"
                    :id "oidc"
                    :email-attr "ocs__data__email"
                    :name-attr "ocs__data__display-name"}
          tdata {} ; Token data (not needed for this test)
          ;; NextCloud's actual response format
          info {:ocs {:data {:id "testuser123"
                             :email "user@nextcloud.local"
                             :display-name "Test User"}}}

          result (process-user-info provider tdata info)]

      ;; Verify the extracted user information
      (t/is (= "oidc" (:backend result)))
      (t/is (= "user@nextcloud.local" (:email result)))
      (t/is (= "Test User" (:fullname result)))
      (t/is (= false (:email-verified result)))
      (t/is (= "oidc" (:provider-id (get-in result [:props :oidc/provider-id])))))))

(t/deftest process-user-info-standard
  (t/testing "Standard OIDC user info processing (for comparison)"
    (let [provider {:type "oidc"
                    :id "oidc"
                    :email-attr "email"  ; Standard path
                    :name-attr "name"}   ; Standard path
          tdata {}
          ;; Standard OIDC response format
          info {:sub "12345"
                :email "user@example.com"
                :name "Standard User"
                :email_verified true}

          result (process-user-info provider tdata info)]

      (t/is (= "oidc" (:backend result)))
      (t/is (= "user@example.com" (:email result)))
      (t/is (= "Standard User" (:fullname result)))
      (t/is (= true (:email-verified result))))))

(t/deftest multiple-nesting-levels
  (t/testing "Deeply nested attribute paths"
    (let [provider {:type "oidc" :id "oidc"}]
      ;; Test with 3 levels of nesting
      (t/is (= [:oidc/level1 :level2 :level3]
               (parse-attr-path provider "level1__level2__level3")))

      ;; Test with 4 levels of nesting
      (t/is (= [:oidc/a :b :c :d]
               (parse-attr-path provider "a__b__c__d"))))))

(t/deftest edge-cases
  (t/testing "Edge cases in attribute path parsing"
    (let [provider {:type "oidc" :id "oidc"}]
      ;; Single attribute (no nesting)
      (t/is (= [:oidc/simple]
               (parse-attr-path provider "simple")))

      ;; Attribute with hyphen (like display-name)
      (t/is (= [:oidc/display-name]
               (parse-attr-path provider "display-name")))

      ;; Nested attribute with hyphen
      (t/is (= [:oidc/ocs :data :display-name]
               (parse-attr-path provider "ocs__data__display-name"))))))

;; Summary test to verify the complete NextCloud integration scenario
(t/deftest nextcloud-integration-scenario
  (t/testing "Complete NextCloud OAuth2 integration scenario"
    (let [;; Configuration that would be set via env vars:
          ;; PENPOT_OIDC_EMAIL_ATTR=ocs__data__email
          ;; PENPOT_OIDC_NAME_ATTR=ocs__data__display-name
          provider {:type "oidc"
                    :id "oidc"
                    :base-uri "https://nextcloud.example.com"
                    :client-id "penpot-client"
                    :email-attr "ocs__data__email"
                    :name-attr "ocs__data__display-name"}

          ;; Simulated response from NextCloud's userinfo endpoint
          nextcloud-response {:ocs
                              {:meta {:status "ok"
                                      :statuscode 100}
                               :data {:id "testuser123"
                                      :email "testuser@nextcloud.local"
                                      :display-name "Test User NextCloud"
                                      :enabled true}}}

          ;; Process the user info
          result (process-user-info provider {} nextcloud-response)]

      ;; Assertions
      (t/is (= "testuser@nextcloud.local" (:email result))
            "Email should be extracted from ocs.data.email")

      (t/is (= "Test User NextCloud" (:fullname result))
            "Name should be extracted from ocs.data.display-name")

      (t/is (= "oidc" (:backend result))
            "Backend should be oidc")

      (t/is (map? (:props result))
            "Props should be included in result")

      ;; Verify the raw NextCloud data is preserved in props
      (t/is (contains? (:props result) :oidc/ocs)
            "Original NextCloud OCS structure should be preserved in props"))))
