@replicas
Feature: a long step keeps its hold

  Background:
    * call read('classpath:features/replicas/setup.feature')

  Scenario: a 100 MB document in one request, answered after 2.5 holds: the hold is extended; no other replica takes the row
    * def acc = call read('classpath:features/replicas/accounts.feature') { linkedin: 1 }
    * def id = acc.linkedinIds[0]
    * def size = 104857600
    * def doc = testFiles.localstack ? testFiles.files['100mb'] : null
    * def link = doc ? doc.url : file('long.pdf', size)
    * def expected = doc ? doc.sha256 : sha('long.pdf', size)
    # the mock takes every byte, then answers 15 s later; the hold is 6 s
    * eval fault({ platform: 'linkedin', call: 'upload_document', kind: 'slow', ms: 15000 })
    * def sent = post(replicaUrls[0], id, 'linkedin/documents', { commentary: 'long', document_url: link, title: 'Long' })
    * def upload = waitUpload(replicaUrls[1], id, sent.uploadId, 360)
    * match upload.status == 'PUBLISHED'
    * def docCalls = mockCalls('linkedin', 'upload_document').calls
    * match docCalls == '#[1]'
    * def took = docCalls[0].end - docCalls[0].at
    * eval R.note('long step: the document call took ' + took + ' ms; hold 6000 ms; sent once')
    * assert took >= 15000
    * match count('linkedin', 'init_document') == 1
    * match count('linkedin', 'post_create') == 1
    * def got = received(docCalls[0].path)
    * match got contains { bytes: '#(size)', pieces: 1, resends: 0 }
    * match got.sha256 == expected
