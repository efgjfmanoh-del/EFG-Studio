package com.efg.studio
import org.junit.Assert.*
import org.junit.Test
import org.json.JSONObject
class ConnectLyricsTest{
 private val raw="""{"freeLyrics":"[Refrão]\nÉ que fui\n[Verso 1]\nVoltei\n[Refrão]\nÉ que fui","music":{"durationSeconds":60},"vocalLines":[{"line":1,"text":"É que fui","startSeconds":17.26,"endSeconds":21.09,"source":"voice","locked":true}],"lineStarts":[{"line":5,"text":"É que fui","startSeconds":35.123}],"wordTimings":[{"line":1,"word":0,"text":"É","lineText":"É que fui","startSeconds":17.26,"endSeconds":17.8,"confidence":0.9,"source":"recognition"},{"line":1,"word":1,"text":"que","lineText":"É que fui","startSeconds":18,"source":"manual"}],"blockPlacements":[{"key":"1:1","label":"Refrão","startSeconds":16.111,"locked":true,"confirmed":true,"lyricRange":{"firstLine":1,"lastLine":1,"text":"É que fui"}}]}"""
 @Test fun exactClocksAndRepeatedRefrains(){val m=ConnectLyrics.parse(JSONObject(raw));assertEquals(1,m.activeLine(17260));assertEquals(0,m.activeWord(17260)?.word);assertNull(m.activeWord(18001));assertNull(m.activeLine(21100));assertEquals(35123,m.start(5));assertNull(m.activeLine(35123));assertTrue(m.placements.single().locked);assertEquals(16111,m.placements.single().start);assertEquals(listOf(1,3,5),m.lines.filter{!it.header}.map{it.index})}
 @Test fun correctionKeepsLocksAndClocks(){val n=ConnectLyrics.parse(JSONObject(ConnectLyrics.editLine(raw,1,"É que voltei")));assertTrue(n.spans.first().locked);assertEquals(17260,n.spans.first().start);assertEquals(16111,n.placements.first().start);assertEquals(2,n.words.size);assertEquals("É que voltei",n.lines.first{it.index==1}.text)}
 @Test fun noInventedEndAndBadReferences(){val n=ConnectLyrics.parse(JSONObject(ConnectLyrics.setStart(raw,3,30123)));assertEquals(30123,n.start(3));assertNull(n.activeLine(30123));assertTrue(runCatching{ConnectLyrics.setStart(raw,1,1)}.isFailure);assertTrue(runCatching{ConnectLyrics.parse(JSONObject(raw.replace("\"word\":0","\"word\":99")))}.isFailure)}
 @Test fun markedInputPreservesAuthorText(){val input="\\\\Tema\\\\\n{Refrão}\nÉ que fui\n{Verso}\nVoltei";val (text,title)=ConnectLyrics.importMarked(input);assertEquals("Tema",title);assertEquals("[Refrão]\nÉ que fui\n[Verso 1]\nVoltei",text)}
 @Test fun canonicalHeadings(){assertEquals("[Refrão]\nÉ que fui",ConnectLyrics.canonical("{Refrão}\nÉ que fui"))}
}
