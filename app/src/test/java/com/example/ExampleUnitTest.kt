package com.example

import com.example.data.remote.CloudExamRepository
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
  @Test
  fun `only verified itsmhamza555 gmail account gets teacher role`() {
    assertTrue(CloudExamRepository.isAuthorizedTeacherEmail("itsmhamza555@gmail.com", true))
    assertTrue(CloudExamRepository.isAuthorizedTeacherEmail("Itsmhamza555@GMAIL.com ", true))
    assertFalse(CloudExamRepository.isAuthorizedTeacherEmail("itsmhamza555@gmail.com", false))
    assertFalse(CloudExamRepository.isAuthorizedTeacherEmail("otherstudent@gmail.com", true))
    assertFalse(CloudExamRepository.isAuthorizedTeacherEmail("", true))
    assertFalse(CloudExamRepository.isAuthorizedTeacherEmail(null, true))
  }
}
