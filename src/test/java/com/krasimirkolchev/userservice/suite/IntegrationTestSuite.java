package com.krasimirkolchev.userservice.suite;

import org.junit.platform.suite.api.IncludeTags;
import org.junit.platform.suite.api.SelectPackages;
import org.junit.platform.suite.api.Suite;
import org.junit.platform.suite.api.SuiteDisplayName;

@Suite
@SuiteDisplayName("User Service - Integration Tests")
@SelectPackages("com.krasimirkolchev.userservice")
@IncludeTags("integration")
public class IntegrationTestSuite {
}