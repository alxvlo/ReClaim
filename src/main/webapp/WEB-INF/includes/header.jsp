<%-- Included by every view. The including page declares the page directive, the c taglib and ${title}. --%>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title><c:out value="${title}"/> &middot; ReClaim</title>
    <link rel="stylesheet" href="https://cdn.jsdelivr.net/npm/bootstrap@5.3.3/dist/css/bootstrap.min.css">
</head>
<body class="bg-light">
<nav class="navbar navbar-expand navbar-dark bg-dark mb-4">
    <div class="container">
        <a class="navbar-brand fw-bold" href="${pageContext.request.contextPath}/app/board">ReClaim</a>
        <c:choose>
            <c:when test="${not empty sessionScope.currentUser}">
                <ul class="navbar-nav me-auto">
                    <li class="nav-item"><a class="nav-link" href="${pageContext.request.contextPath}/app/board">Board</a></li>
                    <li class="nav-item"><a class="nav-link" href="${pageContext.request.contextPath}/app/reports/new">Report an item</a></li>
                </ul>
                <span class="navbar-text me-3"><c:out value="${sessionScope.currentUser.name}"/></span>
                <form method="post" action="${pageContext.request.contextPath}/logout" class="d-inline">
                    <button type="submit" class="btn btn-outline-light btn-sm">Log out</button>
                </form>
            </c:when>
            <c:otherwise>
                <div class="ms-auto">
                    <a class="btn btn-outline-light btn-sm" href="${pageContext.request.contextPath}/login">Log in</a>
                    <a class="btn btn-light btn-sm" href="${pageContext.request.contextPath}/register">Register</a>
                </div>
            </c:otherwise>
        </c:choose>
    </div>
</nav>
<main class="container">
<c:if test="${not empty sessionScope.flash}">
    <div class="alert alert-success"><c:out value="${sessionScope.flash}"/></div>
    <c:remove var="flash" scope="session"/>
</c:if>
<c:if test="${not empty error}">
    <div class="alert alert-danger"><c:out value="${error}"/></div>
</c:if>
<c:if test="${not empty errors}">
    <div class="alert alert-danger">
        <ul class="mb-0">
            <c:forEach var="e" items="${errors}"><li><c:out value="${e}"/></li></c:forEach>
        </ul>
    </div>
</c:if>
