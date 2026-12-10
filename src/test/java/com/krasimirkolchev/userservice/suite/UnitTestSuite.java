package com.krasimirkolchev.userservice.suite;

import org.junit.platform.suite.api.ExcludeTags;
import org.junit.platform.suite.api.SelectPackages;
import org.junit.platform.suite.api.Suite;
import org.junit.platform.suite.api.SuiteDisplayName;

@Suite
@SuiteDisplayName("User Service - Unit Tests")
@SelectPackages("com.krasimirkolchev.userservice")
@ExcludeTags("integration")
public class UnitTestSuite {
}