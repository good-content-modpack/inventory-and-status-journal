import re
import runpy
import unittest
from pathlib import Path

scanner = runpy.run_path(str(Path(__file__).with_name('check-reflection.py')))


def detected(text, kotlin=True):
    code = scanner['source_only'](text, kotlin)
    return any(re.search(pattern, code) for pattern in scanner['PATTERNS'])


class ReflectionBoundaryTest(unittest.TestCase):
    def test_implicit_and_explicit_property(self):
        for text in ('javaClass.declaredMethods', 'other.javaClass  .  declaredFields', 'other?.javaClass ?. fields'):
            self.assertTrue(detected(text), text)
        self.assertFalse(detected('anotherjavaClass.methods + javaClass.simpleName'))

    def test_template_expressions_are_code(self):
        for text in ('"${Class.forName(name)}"', '""" ${Class.forName(name)} """',
                     '"${run { /* } */ "${Class.forName(name)}" }}"'):
            self.assertTrue(detected(text), text)
        for text in ('"Class.forName(name)"', r'"\${Class.forName(name)}"', '/* /* x */ Class.forName(name) */'):
            self.assertFalse(detected(text), text)
        self.assertFalse(detected('"${Class.forName(name)}"', kotlin=False))

    def test_newlines_and_offsets_survive_masking(self):
        text = '// comment\nval x = """ before\n${ Class.forName(name) }\nafter"""'
        code = scanner['source_only'](text, True)
        self.assertEqual(len(text), len(code))
        self.assertEqual(text.index('Class.'), code.index('Class.'))
        self.assertEqual(text.count('\n'), code.count('\n'))
