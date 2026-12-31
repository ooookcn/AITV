import os
import sys
import json
from importlib.machinery import SourceFileLoader


def spider(cache, api, file_name=None):
    name = file_name or 'spider.py'
    os.makedirs(cache, exist_ok=True)
    path = os.path.join(cache, name)
    download(path, api)
    if cache not in sys.path:
        sys.path.insert(0, cache)
    return SourceFileLoader(name.split('.')[0], path).load_module().Spider()


def download(path, api):
    if api.startswith('http://') or api.startswith('https://'):
        writeFile(path, fetchBytes(api))
    elif api.startswith('file://'):
        with open(api[7:], 'rb') as f:
            writeFile(path, f.read())
    else:
        writeFile(path, str.encode(api))


def fetchBytes(url):
    try:
        import requests
        return requests.get(url, timeout=15, verify=False, allow_redirects=True).content
    except ImportError:
        import ssl
        import urllib.request
        ctx = ssl._create_unverified_context()
        return urllib.request.urlopen(url, context=ctx, timeout=15).read()


def writeFile(path, content):
    with open(path, 'wb') as f:
        f.write(content)


def str2json(content):
    return json.loads(content)


def getDependence(ru):
    result = ru.getDependence()
    return result


def getName(ru):
    result = ru.getName()
    return result


def init(ru, extend):
    ru.init(extend)


def homeContent(ru, filter):
    result = ru.homeContent(filter)
    formatJo = json.dumps(result, ensure_ascii=False)
    return formatJo


def homeVideoContent(ru):
    result = ru.homeVideoContent()
    formatJo = json.dumps(result, ensure_ascii=False)
    return formatJo


def categoryContent(ru, tid, pg, filter, extend):
    result = ru.categoryContent(tid, pg, filter, str2json(extend))
    formatJo = json.dumps(result, ensure_ascii=False)
    return formatJo


def detailContent(ru, array):
    result = ru.detailContent(str2json(array))
    formatJo = json.dumps(result, ensure_ascii=False)
    return formatJo


def searchContent(ru, key, quick, pg="1"):
    result = ru.searchContent(key, quick, pg)
    formatJo = json.dumps(result, ensure_ascii=False)
    return formatJo


def playerContent(ru, flag, id, vipFlags):
    result = ru.playerContent(flag, id, str2json(vipFlags))
    formatJo = json.dumps(result, ensure_ascii=False)
    return formatJo


def liveContent(ru, url):
    result = ru.liveContent(url)
    return result


def localProxy(ru, param):
    result = ru.localProxy(str2json(param))
    return result


def action(ru, action):
    result = ru.action(action)
    formatJo = json.dumps(result, ensure_ascii=False)
    return formatJo


def destroy(ru):
    ru.destroy()


def run():
    pass


if __name__ == '__main__':
    run()
