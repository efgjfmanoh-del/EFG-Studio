package com.efg.studio
import org.junit.Assert.*
import org.junit.Test
class AudioDiagnosticPolicyTest{
 @Test fun noInventedFailure(){assertTrue(AudioDiagnosticPolicy.signals(0,0,0,0,0).isEmpty());assertEquals(listOf("xrun_counter_unavailable"),AudioDiagnosticPolicy.signals(-1,0,0,0,0))}
 @Test fun correlatesTransportCaptureAndWork(){val s=AudioDiagnosticPolicy.signals(4,256,12,100,6);assertEquals(listOf("transport_xrun","capture_fifo_loss","processing_over_budget","input_clipping"),s)}
 @Test fun errorClassDoesNotExportRawMessage(){assertEquals("capture_fifo",AudioDiagnosticPolicy.errorKind("Oboe: capture FIFO overflow"));assertEquals("route",AudioDiagnosticPolicy.errorKind("Oboe: USB route changed"));assertEquals("other",AudioDiagnosticPolicy.errorKind("/private/project.wav secret"));assertEquals("other",AudioDiagnosticPolicy.errorKind("mistake.wav"));assertEquals("take_io",AudioDiagnosticPolicy.errorKind("Falha ao finalizar take: disk full"));assertEquals("none",AudioDiagnosticPolicy.errorKind(null))}
}
