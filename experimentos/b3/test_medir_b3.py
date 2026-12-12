"""Pruebas sintéticas del parser; no son datos experimentales."""

import unittest

from medir_b3 import analizar_salida


def resumen(estados, errores=""):
    return f"""
Summary:
  Average: 0.0123 secs
  Requests/sec: 1234.5678
Latency distribution:
  95%% in 0.0234 secs
Status code distribution:
{estados}
{errores}
"""


class AnalizarSalidaTests(unittest.TestCase):
    def test_conversion_unidades(self):
        datos = analizar_salida(resumen("  [200] 500 responses"), 500)
        self.assertAlmostEqual(datos["latencia_media_ms"], 12.3)
        self.assertAlmostEqual(datos["p95_ms"], 23.4)
        self.assertEqual(datos["solicitudes_por_s"], 1234.5678)
        self.assertEqual(datos["errores_pct"], 0)

    def test_errores_http_y_transporte(self):
        texto = resumen(
            "  [200] 450 responses\n  [429] 30 responses\n  [503] 10 responses",
            "Error distribution:\n  [10] timeout",
        )
        self.assertEqual(analizar_salida(texto, 500)["errores_pct"], 10)

    def test_respuestas_sin_contabilizar(self):
        with self.assertRaises(ValueError):
            analizar_salida(resumen("  [200] 499 responses"), 500)

    def test_p95_ausente(self):
        texto = resumen("  [200] 500 responses").replace("95%%", "90%%")
        with self.assertRaises(ValueError):
            analizar_salida(texto, 500)

    def test_salida_vacia(self):
        with self.assertRaises(ValueError):
            analizar_salida("", 500)


if __name__ == "__main__":
    unittest.main()
